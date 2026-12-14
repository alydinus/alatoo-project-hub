import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Route, Routes } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import type { Card, UserView } from '../types';
import { renderWithProviders } from '../test/harness';
import { mockFetch, requestsFor } from '../test/fetchMock';
import { ProjectPage } from './ProjectPage';

const moderator: UserView = { id: 4, name: 'Модератор', email: 'm@alatoo.edu.kg', role: 'FACULTY_MODERATOR' };

function makeCard(overrides: Partial<Card>): Card {
  return {
    id: 5,
    type: 'THESIS',
    status: 'MODERATION',
    year: 2026,
    visibility: 'INTERNAL',
    unitId: 1,
    programId: null,
    unitName: { ru: 'Факультет', ky: 'Факультет', en: 'Faculty' },
    programName: null,
    translations: { ru: { title: 'Тема', abstract: 'Описание' } },
    members: [{ fullName: 'Иван', role: 'LEADER', linked: true }],
    tags: [],
    source: 'SUBMISSION',
    attachments: [],
    createdAt: '2026-01-01T00:00:00Z',
    parentProjectId: null,
    supervisorId: null,
    version: 1,
    updatedAt: '2026-01-01T00:00:00Z',
    canEdit: false,
    allowedTransitions: [],
    canEditMembers: false,
    canMakePublic: true,
    returnComment: null,
    ...overrides,
  };
}

function renderCard(card: Card) {
  const fetch = mockFetch({
    'GET /api/me': { body: { user: moderator, googleSignIn: false } },
    'GET /api/projects/5': { body: card },
    'POST /api/projects/5/status': { body: card },
  });
  renderWithProviders(
    <Routes>
      <Route path="/projects/:id" element={<ProjectPage />} />
    </Routes>,
    '/projects/5',
  );
  return fetch;
}

describe('ProjectPage', () => {
  it('shows one button per allowed transition and no others', async () => {
    renderCard(makeCard({ allowedTransitions: ['RECRUITING', 'IDEA'] }));

    expect(await screen.findByRole('button', { name: 'Одобрить' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Вернуть на доработку' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Начать работу' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Редактировать' })).toBeNull();
  });

  it('shows no transition buttons when the card allows none', async () => {
    renderCard(makeCard({ allowedTransitions: [] }));

    await screen.findByRole('heading', { name: 'Тема' });
    expect(screen.queryByRole('button', { name: 'Одобрить' })).toBeNull();
    expect(screen.queryByLabelText('Комментарий')).toBeNull();
  });

  it('hides the comment hint when the card does not allow returning the project', async () => {
    renderCard(makeCard({ allowedTransitions: ['RECRUITING'] }));

    await screen.findByRole('button', { name: 'Одобрить' });
    expect(document.getElementById('status-comment-hint')).toBeNull();
    expect(screen.getByLabelText('Комментарий').getAttribute('aria-describedby')).toBeNull();
  });

  it('requires a comment before returning a project', async () => {
    const fetch = renderCard(makeCard({ allowedTransitions: ['IDEA'] }));
    fireEvent.click(await screen.findByRole('button', { name: 'Вернуть на доработку' }));

    expect(await screen.findByText('Укажите комментарий, чтобы вернуть проект на доработку.')).toBeTruthy();
    expect(requestsFor(fetch).some((request) => request.method === 'POST')).toBe(false);

    fireEvent.change(screen.getByLabelText('Комментарий'), { target: { value: 'Уточните цель' } });
    fireEvent.click(screen.getByRole('button', { name: 'Вернуть на доработку' }));

    await waitFor(() =>
      expect(
        requestsFor(fetch).some(
          (request) =>
            request.method === 'POST' &&
            request.url === '/api/projects/5/status' &&
            request.body?.comment === 'Уточните цель' &&
            request.body?.version === 1,
        ),
      ).toBe(true),
    );
  });

  it('keeps the page on screen during the reload and announces the new status', async () => {
    const card = makeCard({ allowedTransitions: ['RECRUITING'] });
    const changed = makeCard({ status: 'RECRUITING', allowedTransitions: [], version: 2 });
    let release: () => void = () => undefined;
    const gate = new Promise<void>((resolve) => {
      release = resolve;
    });
    let loads = 0;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
        const url = String(input);
        const method = init?.method ?? 'GET';
        if (url === '/api/me') {
          return new Response(JSON.stringify({ user: moderator, googleSignIn: false }), {
            headers: { 'Content-Type': 'application/json' },
          });
        }
        if (url === '/api/projects/5' && method === 'GET') {
          loads += 1;
          if (loads > 1) {
            await gate;
          }
          return new Response(JSON.stringify(loads === 1 ? card : changed), {
            headers: { 'Content-Type': 'application/json' },
          });
        }
        if (url === '/api/projects/5/status' && method === 'POST') {
          return new Response(JSON.stringify(changed), { headers: { 'Content-Type': 'application/json' } });
        }
        return new Response(null, { status: 404 });
      }),
    );
    renderWithProviders(
      <Routes>
        <Route path="/projects/:id" element={<ProjectPage />} />
      </Routes>,
      '/projects/5',
    );

    fireEvent.click(await screen.findByRole('button', { name: 'Одобрить' }));

    const note = await screen.findByText('Статус изменён: Набор команды.');
    expect(note.getAttribute('role')).toBe('status');
    expect(document.activeElement).toBe(note);
    expect(screen.getByRole('heading', { name: 'Тема' })).toBeTruthy();

    release();
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Одобрить' })).toBeNull());
    expect(screen.getByRole('heading', { name: 'Тема' })).toBeTruthy();
  });
});
