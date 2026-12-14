import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Route, Routes } from 'react-router';
import { describe, expect, it } from 'vitest';
import { renderWithProviders } from '../test/harness';
import { mockFetch, requestsFor } from '../test/fetchMock';
import { CatalogPage } from '../pages/CatalogPage';
import { Layout } from './Layout';
import type { UserView } from '../types';

const student: UserView = { id: 2, name: 'Студент', email: 's@alatoo.edu.kg', role: 'STUDENT' };
const reference = { units: [], programs: [], tags: [], supervisors: [] };
const signedInCatalog = {
  items: [
    {
      id: 11,
      type: 'THESIS',
      status: 'RECRUITING',
      year: 2026,
      visibility: 'INTERNAL',
      unitId: 1,
      programId: null,
      translations: { ru: { title: 'Проект студента', abstract: 'Описание' } },
      members: [],
      tags: [],
    },
  ],
  total: 1,
  page: 0,
  size: 20,
};
const guestCatalog = { items: [], total: 0, page: 0, size: 20 };

function renderLayout(replies: Parameters<typeof mockFetch>[0]) {
  const fetch = mockFetch(replies);
  renderWithProviders(
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<CatalogPage />} />
      </Route>
    </Routes>,
    '/',
  );
  return fetch;
}

describe('Layout', () => {
  it('requests the catalog again after sign-out', async () => {
    const replies: Parameters<typeof mockFetch>[0] = {
      'GET /api/me': { body: { user: student, googleSignIn: false } },
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: signedInCatalog },
      'POST /api/logout': { status: 204 },
    };
    const fetch = renderLayout(replies);
    await screen.findByText('Проект студента');

    replies['GET /api/me'] = { body: { user: null, googleSignIn: true } };
    replies['GET /api/projects'] = { body: guestCatalog };
    fireEvent.click(screen.getByRole('button', { name: 'Выйти' }));

    await screen.findByText('Найдено: 0');
    expect(screen.queryByText('Проект студента')).toBeNull();
    const catalogRequests = requestsFor(fetch).filter((request) => request.url.startsWith('/api/projects'));
    expect(catalogRequests.length).toBeGreaterThanOrEqual(2);
  });

  it('shows the guest header when reading /api/me fails after sign-out', async () => {
    const replies: Parameters<typeof mockFetch>[0] = {
      'GET /api/me': { body: { user: student, googleSignIn: false } },
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: signedInCatalog },
      'POST /api/logout': { status: 204 },
    };
    renderLayout(replies);
    await screen.findByText('Проект студента');

    replies['GET /api/me'] = { status: 500 };
    replies['GET /api/projects'] = { body: guestCatalog };
    fireEvent.click(screen.getByRole('button', { name: 'Выйти' }));

    expect(await screen.findByRole('link', { name: 'Войти' })).toBeTruthy();
    expect(screen.queryByText('Вы вошли как Студент')).toBeNull();
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('requests the catalog once for a signed-in user', async () => {
    const fetch = renderLayout({
      'GET /api/me': { body: { user: student, googleSignIn: false } },
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: signedInCatalog },
    });
    await screen.findByText('Проект студента');

    const catalogRequests = requestsFor(fetch).filter((request) => request.url.startsWith('/api/projects'));
    expect(catalogRequests).toHaveLength(1);
  });

  it('keeps the user and shows an error when sign-out fails', async () => {
    renderLayout({
      'GET /api/me': { body: { user: student, googleSignIn: false } },
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: signedInCatalog },
      'POST /api/logout': { status: 500 },
    });
    await screen.findByText('Проект студента');

    fireEvent.click(screen.getByRole('button', { name: 'Выйти' }));

    expect((await screen.findByRole('alert')).textContent).toBe('Не удалось выйти. Попробуйте ещё раз.');
    await waitFor(() => expect(screen.getByText('Вы вошли как Студент')).toBeTruthy());
    expect(screen.getByText('Проект студента')).toBeTruthy();
  });
});
