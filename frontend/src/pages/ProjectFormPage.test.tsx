import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Link, Route, Routes } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import { App } from '../App';
import type { Card } from '../types';
import { renderWithProviders } from '../test/harness';
import { mockFetch } from '../test/fetchMock';
import { ProjectFormPage } from './ProjectFormPage';

const reference = { units: [{ id: 1, type: 'FACULTY', nameRu: 'Факультет', nameKy: 'Факультет', nameEn: 'Faculty' }], programs: [], tags: [], supervisors: [] };

function renderNewProject(user: object | null) {
  mockFetch({
    'GET /api/me': { body: { user, googleSignIn: true } },
    'GET /api/reference': { body: reference },
  });
  renderWithProviders(
    <Routes>
      <Route path="/projects/new" element={<ProjectFormPage />} />
    </Routes>,
    '/projects/new',
  );
}

describe('ProjectFormPage', () => {
  it('asks a guest to sign in before creating a project', async () => {
    renderNewProject(null);

    expect(await screen.findByText('Чтобы создать проект, войдите в систему.')).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Войти' }).getAttribute('href')).toBe('/login');
    expect(screen.queryByRole('button', { name: 'Сохранить' })).toBeNull();
  });

  it('explains to a supervisor that the role cannot create projects', async () => {
    renderNewProject({ id: 3, name: 'Руководитель', email: 'r@alatoo.edu.kg', role: 'SUPERVISOR' });

    expect(
      await screen.findByText(
        'Ваша роль не позволяет создавать проекты. Проекты создают студенты, а модераторы вносят их вручную.',
      ),
    ).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Сохранить' })).toBeNull();
  });

  it('shows the newer text and version when the edit page is opened again after the new page', async () => {
    const user = { id: 2, name: 'Студент', email: 's@alatoo.edu.kg', role: 'STUDENT' };
    const json = (body: unknown) =>
      new Response(JSON.stringify(body), { headers: { 'Content-Type': 'application/json' } });
    const cardVersion = (version: number, title: string): Card => ({
      id: 1,
      type: 'THESIS',
      status: 'IDEA',
      year: 2026,
      visibility: 'INTERNAL',
      unitId: 1,
      programId: null,
      unitName: { ru: 'Факультет', ky: 'Факультет', en: 'Faculty' },
      programName: null,
      translations: { ru: { title, abstract: 'Описание' } },
      members: [],
      tags: [],
      source: 'SUBMISSION',
      attachments: [],
      createdAt: '2026-01-01T00:00:00Z',
      parentProjectId: null,
      supervisorId: null,
      version,
      updatedAt: '2026-01-01T00:00:00Z',
      canEdit: true,
      canEditMembers: false,
      canMakePublic: true,
      allowedTransitions: [],
      returnComment: null,
    });
    let loads = 0;
    const fetch = vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method ?? 'GET';
      if (url === '/api/me') {
        return json({ user, googleSignIn: true });
      }
      if (url === '/api/reference') {
        return json(reference);
      }
      if (url === '/api/projects/1' && method === 'GET') {
        loads += 1;
        return json(loads === 1 ? cardVersion(1, 'Первая версия') : cardVersion(2, 'Вторая версия'));
      }
      if (url === '/api/projects/1' && method === 'PUT') {
        return json(cardVersion(3, 'Сохранено'));
      }
      return new Response(null, { status: 404 });
    });
    vi.stubGlobal('fetch', fetch);
    renderWithProviders(
      <>
        <Link to="/projects/new">Тест: новый</Link>
        <Link to="/projects/1/edit">Тест: правка</Link>
        <App />
      </>,
      '/projects/1/edit',
    );
    expect(await screen.findByDisplayValue('Первая версия')).toBeTruthy();

    fireEvent.click(screen.getByRole('link', { name: 'Тест: новый' }));
    expect(await screen.findByRole('heading', { name: 'Новый проект' })).toBeTruthy();
    expect((screen.getByLabelText('Название (Русский)') as HTMLInputElement).value).toBe('');

    fireEvent.click(screen.getByRole('link', { name: 'Тест: правка' }));
    expect(await screen.findByDisplayValue('Вторая версия')).toBeTruthy();
    expect(screen.queryByDisplayValue('Первая версия')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }));

    await waitFor(() => {
      const put = fetch.mock.calls.find(([, init]) => init?.method === 'PUT');
      expect(put).toBeDefined();
      const body = JSON.parse(String(put?.[1]?.body)) as { version: number; translations: { ru: { title: string } } };
      expect(body.version).toBe(2);
      expect(body.translations.ru.title).toBe('Вторая версия');
    });
  });
});
