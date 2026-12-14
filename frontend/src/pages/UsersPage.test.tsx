import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Route, Routes } from 'react-router';
import { describe, expect, it } from 'vitest';
import type { UserView } from '../types';
import { renderWithProviders } from '../test/harness';
import { mockFetch, requestsFor } from '../test/fetchMock';
import { UsersPage } from './UsersPage';

const admin: UserView = { id: 1, name: 'Админ', email: 'a@alatoo.edu.kg', role: 'ADMIN' };
const target: UserView = { id: 2, name: 'Студент Один', email: 's1@alatoo.edu.kg', role: 'STUDENT' };
const userPage = { items: [target], total: 1, page: 0, size: 20 };

function renderUsers() {
  return mockFetch({
    'GET /api/me': { body: { user: admin, googleSignIn: false } },
    'GET /api/users': { body: userPage },
    'PUT /api/users/2/role': { body: { ...target, role: 'PARTNER' } },
  });
}

function puts(fetch: ReturnType<typeof renderUsers>) {
  return requestsFor(fetch).filter((request) => request.method === 'PUT');
}

describe('UsersPage', () => {
  it('changing the select alone sends nothing', async () => {
    const fetch = renderUsers();
    renderWithProviders(
      <Routes>
        <Route path="/users" element={<UsersPage />} />
      </Routes>,
      '/users',
    );
    const select = await screen.findByRole('combobox', { name: 'Роль: Студент Один' });

    fireEvent.change(select, { target: { value: 'PARTNER' } });

    expect(puts(fetch)).toHaveLength(0);
    expect((select as HTMLSelectElement).value).toBe('PARTNER');
    expect(screen.getByRole('button', { name: 'Сохранить роль' })).toHaveProperty('disabled', false);
  });

  it('saves the chosen role with the button and keeps the row mounted', async () => {
    const fetch = renderUsers();
    renderWithProviders(
      <Routes>
        <Route path="/users" element={<UsersPage />} />
      </Routes>,
      '/users',
    );
    const select = await screen.findByRole('combobox', { name: 'Роль: Студент Один' });
    fireEvent.change(select, { target: { value: 'PARTNER' } });

    fireEvent.click(screen.getByRole('button', { name: 'Сохранить роль' }));

    await waitFor(() => expect(puts(fetch)).toHaveLength(1));
    expect(puts(fetch)[0].body).toEqual({ role: 'PARTNER' });
    expect(select.isConnected).toBe(true);
    await waitFor(() => expect(screen.getByText('Роль пользователя «Студент Один» изменена.')).toBeTruthy());
  });
});
