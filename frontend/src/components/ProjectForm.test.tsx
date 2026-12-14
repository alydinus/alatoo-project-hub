import { fireEvent, screen, waitFor } from '@testing-library/react';
import type { ReactNode } from 'react';
import { describe, expect, it } from 'vitest';
import type { Card, Reference, UserView } from '../types';
import { renderWithProviders } from '../test/harness';
import { mockFetch, requestsFor } from '../test/fetchMock';
import { ProjectForm } from './ProjectForm';

const reference: Reference = {
  units: [{ id: 1, type: 'FACULTY', nameRu: 'Факультет', nameKy: 'Факультет', nameEn: 'Faculty' }],
  programs: [{ id: 3, unitId: 1, name: 'Информатика', level: 'BACHELOR' }],
  tags: [],
  supervisors: [{ id: 9, name: 'Супервизор' }],
};
const student: UserView = { id: 2, name: 'Студент', email: 's@alatoo.edu.kg', role: 'STUDENT' };
const moderator: UserView = { id: 4, name: 'Модератор', email: 'm@alatoo.edu.kg', role: 'FACULTY_MODERATOR' };

function makeCard(overrides: Partial<Card>): Card {
  return {
    id: 5,
    type: 'THESIS',
    status: 'IDEA',
    year: 2026,
    visibility: 'INTERNAL',
    unitId: 1,
    programId: null,
    unitName: { ru: 'Факультет', ky: 'Факультет', en: 'Faculty' },
    programName: null,
    translations: { ru: { title: 'Старое', abstract: 'Старое описание' } },
    members: [],
    tags: [],
    source: 'SUBMISSION',
    attachments: [],
    createdAt: '2026-01-01T00:00:00Z',
    parentProjectId: null,
    supervisorId: null,
    version: 7,
    updatedAt: '2026-01-01T00:00:00Z',
    canEdit: true,
    canEditMembers: false,
    canMakePublic: true,
    allowedTransitions: [],
    returnComment: null,
    ...overrides,
  };
}

function fillRussian(title: string, abstract: string) {
  fireEvent.change(screen.getByLabelText('Название (Русский)'), { target: { value: title } });
  fireEvent.change(screen.getByLabelText('Аннотация (Русский)'), { target: { value: abstract } });
}

function submit() {
  fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }));
}

function bodyOf(fetch: ReturnType<typeof mockFetch>, method: string, url: string) {
  const request = requestsFor(fetch).find((item) => item.method === method && item.url === url);
  return request?.body ?? {};
}

function renderForm(ui: ReactNode) {
  return renderWithProviders(ui, '/projects/new');
}

describe('ProjectForm', () => {
  it('sends a student submission without status or members', async () => {
    const fetch = mockFetch({ 'POST /api/projects': { status: 201, body: { id: 77 } } });
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);
    fillRussian('Тема', 'Описание');
    fireEvent.change(screen.getByLabelText('Подразделение'), { target: { value: '1' } });

    submit();

    await waitFor(() => expect(bodyOf(fetch, 'POST', '/api/projects')).toHaveProperty('translations'));
    const body = bodyOf(fetch, 'POST', '/api/projects');
    expect(body).not.toHaveProperty('status');
    expect(body).not.toHaveProperty('members');
    expect(body).not.toHaveProperty('version');
    expect(body.translations).toEqual({ ru: { title: 'Тема', abstract: 'Описание' } });
  });

  it('sends status and plain members for a moderator', async () => {
    const fetch = mockFetch({ 'POST /api/projects': { status: 201, body: { id: 78 } } });
    renderForm(<ProjectForm reference={reference} parentId={null} user={moderator} />);
    fillRussian('Тема', 'Описание');
    fireEvent.change(screen.getByLabelText('Подразделение'), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText('Начальный статус'), { target: { value: 'RECRUITING' } });
    fireEvent.click(screen.getByRole('button', { name: 'Добавить участника' }));
    fireEvent.change(screen.getByLabelText('Имя участника'), { target: { value: 'Иван Петров' } });

    submit();

    await waitFor(() => expect(bodyOf(fetch, 'POST', '/api/projects')).toHaveProperty('status'));
    const body = bodyOf(fetch, 'POST', '/api/projects');
    expect(body.status).toBe('RECRUITING');
    expect(body.members).toEqual([{ fullName: 'Иван Петров', role: 'MEMBER' }]);
  });

  it('sends the version on edit', async () => {
    const fetch = mockFetch({ 'PUT /api/projects/5': { body: makeCard({ version: 8 }) } });
    renderForm(<ProjectForm reference={reference} card={makeCard({})} parentId={null} user={student} />);
    fillRussian('Новое название', 'Описание');

    submit();

    await waitFor(() => expect(bodyOf(fetch, 'PUT', '/api/projects/5')).toHaveProperty('version'));
    expect(bodyOf(fetch, 'PUT', '/api/projects/5').version).toBe(7);
  });

  it('keeps a supervisor without an account when editing', async () => {
    const fetch = mockFetch({ 'PUT /api/projects/5': { body: makeCard({}) } });
    renderForm(
      <ProjectForm
        reference={reference}
        card={makeCard({
          canEditMembers: true,
          members: [{ fullName: 'Внешний Руководитель', role: 'SUPERVISOR', linked: false }],
        })}
        parentId={null}
        user={moderator}
      />,
    );
    expect((screen.getByLabelText('Имя участника') as HTMLInputElement).value).toBe('Внешний Руководитель');
    expect((screen.getByLabelText('Роль участника') as HTMLSelectElement).value).toBe('SUPERVISOR');

    submit();

    await waitFor(() => expect(bodyOf(fetch, 'PUT', '/api/projects/5')).toHaveProperty('members'));
    expect(bodyOf(fetch, 'PUT', '/api/projects/5').members).toEqual([
      { fullName: 'Внешний Руководитель', role: 'SUPERVISOR' },
    ]);
  });

  it('sends members on edit only when the server allows editing them', async () => {
    const fetch = mockFetch({ 'PUT /api/projects/5': { body: makeCard({}) } });
    renderForm(<ProjectForm reference={reference} card={makeCard({ canEditMembers: false })} parentId={null} user={moderator} />);
    expect(screen.queryByRole('button', { name: 'Добавить участника' })).toBeNull();

    submit();

    await waitFor(() => expect(bodyOf(fetch, 'PUT', '/api/projects/5')).toHaveProperty('version'));
    expect(bodyOf(fetch, 'PUT', '/api/projects/5')).not.toHaveProperty('members');
  });

  it('shows the consent box only when the project is about to become public', async () => {
    renderForm(
      <ProjectForm
        reference={reference}
        card={makeCard({ visibility: 'PUBLIC' })}
        parentId={null}
        user={student}
      />,
    );
    expect(screen.queryByRole('checkbox', { name: 'Я согласен(на) опубликовать карточку проекта в каталоге.' })).toBeNull();
    expect(screen.getByText(/Согласие на публикацию карточки записано/)).toBeTruthy();

    fireEvent.click(screen.getByLabelText('Только внутри вуза'));
    fireEvent.click(screen.getByLabelText('Публично'));

    const consent = screen.getByRole('checkbox', { name: 'Я согласен(на) опубликовать карточку проекта в каталоге.' });
    expect((consent as HTMLInputElement).checked).toBe(false);
    expect(screen.queryByText(/Согласие на публикацию карточки записано/)).toBeNull();
  });

  it('offers only the project types the role can create', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={moderator} />);
    const select = screen.getByLabelText('Тип проекта') as HTMLSelectElement;

    expect(Array.from(select.options).map((option) => option.value)).toEqual(['THESIS', 'RESEARCH']);
    expect(select.value).toBe('THESIS');
  });

  it('offers every project type to a student', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);
    const select = screen.getByLabelText('Тип проекта') as HTMLSelectElement;

    expect(Array.from(select.options).map((option) => option.value)).toEqual([
      'THESIS',
      'STARTUP',
      'RESEARCH',
      'PARTNER_TASK',
    ]);
  });

  it('leaves the startup status out of the initial status for a faculty moderator', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={moderator} />);
    const select = screen.getByLabelText('Начальный статус') as HTMLSelectElement;

    expect(Array.from(select.options).map((option) => option.value)).not.toContain('STARTUP');
    expect(Array.from(select.options).map((option) => option.value)).toContain('RECRUITING');
  });

  it('keeps the type of an existing project selectable when the role cannot create it', () => {
    renderForm(
      <ProjectForm reference={reference} card={makeCard({ type: 'STARTUP', status: 'IDEA' })} parentId={null} user={moderator} />,
    );
    const select = screen.getByLabelText('Тип проекта') as HTMLSelectElement;

    expect(Array.from(select.options).map((option) => option.value)).toContain('STARTUP');
    expect(select.value).toBe('STARTUP');
  });

  it('disables the public choice when the card says the viewer cannot make it public', () => {
    renderForm(
      <ProjectForm reference={reference} card={makeCard({ canMakePublic: false })} parentId={null} user={moderator} />,
    );

    expect((screen.getByLabelText('Публично') as HTMLInputElement).disabled).toBe(true);
    expect(screen.getByText('Сделать проект публичным может только его руководитель-студент.')).toBeTruthy();
    expect((screen.getByLabelText('Только внутри вуза') as HTMLInputElement).disabled).toBe(false);
  });

  it('keeps the public choice enabled when the project is already public', () => {
    renderForm(
      <ProjectForm
        reference={reference}
        card={makeCard({ canMakePublic: false, visibility: 'PUBLIC' })}
        parentId={null}
        user={moderator}
      />,
    );

    expect((screen.getByLabelText('Публично') as HTMLInputElement).disabled).toBe(false);
  });

  it('rejects a title made only of spaces at the field', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);
    const title = screen.getByLabelText('Название (Русский)') as HTMLInputElement;

    fireEvent.change(title, { target: { value: '   ' } });
    expect(title.checkValidity()).toBe(false);

    fireEvent.change(title, { target: { value: 'Тема' } });
    expect(title.checkValidity()).toBe(true);
  });

  it('rejects an abstract made only of spaces at the field', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);
    const abstract = screen.getByLabelText('Аннотация (Русский)') as HTMLTextAreaElement;

    fireEvent.change(abstract, { target: { value: '  \n ' } });
    expect(abstract.checkValidity()).toBe(false);
  });

  it('accepts only http and https links', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);
    fireEvent.click(screen.getByRole('button', { name: 'Добавить ссылку' }));
    const link = screen.getByLabelText('Адрес (https://…)') as HTMLInputElement;

    fireEvent.change(link, { target: { value: 'ftp://example.org/file' } });
    expect(link.checkValidity()).toBe(false);

    fireEvent.change(link, { target: { value: 'https://example.org/demo' } });
    expect(link.checkValidity()).toBe(true);
  });

  it('shows the unit names in the interface language', () => {
    localStorage.setItem('hub.lang', 'en');
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);

    expect(screen.getByRole('option', { name: 'Faculty' })).toBeTruthy();
  });

  it('keeps the input when the server refuses with 400', async () => {
    mockFetch({ 'PUT /api/projects/5': { status: 400, body: { title: 'Bad request' } } });
    renderForm(<ProjectForm reference={reference} card={makeCard({})} parentId={null} user={student} />);
    fillRussian('Введённое название', 'Введённое описание');

    submit();

    expect(await screen.findByText('Сервер не принял данные. Проверьте поля формы.')).toBeTruthy();
    expect((screen.getByLabelText('Название (Русский)') as HTMLInputElement).value).toBe('Введённое название');
    expect((screen.getByLabelText('Аннотация (Русский)') as HTMLTextAreaElement).value).toBe('Введённое описание');
  });

  it('keeps the stored unit and program of a project whose unit is deactivated', async () => {
    const fetch = mockFetch({ 'PUT /api/projects/5': { body: makeCard({}) } });
    renderForm(
      <ProjectForm
        reference={reference}
        card={makeCard({
          unitId: 2,
          programId: 8,
          unitName: { ru: 'Закрытый центр', ky: 'Закрытый центр', en: 'Closed centre' },
          programName: 'Старая программа',
        })}
        parentId={null}
        user={student}
      />,
    );
    expect((screen.getByLabelText('Подразделение') as HTMLSelectElement).value).toBe('2');
    expect((screen.getByLabelText('Программа') as HTMLSelectElement).value).toBe('8');

    submit();

    await waitFor(() => expect(bodyOf(fetch, 'PUT', '/api/projects/5')).toHaveProperty('unitId'));
    expect(bodyOf(fetch, 'PUT', '/api/projects/5').unitId).toBe(2);
    expect(bodyOf(fetch, 'PUT', '/api/projects/5').programId).toBe(8);
  });

  it('rejects a member name made only of spaces at the field', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={moderator} />);
    fireEvent.click(screen.getByRole('button', { name: 'Добавить участника' }));
    const name = screen.getByLabelText('Имя участника') as HTMLInputElement;

    fireEvent.change(name, { target: { value: '   ' } });
    expect(name.checkValidity()).toBe(false);

    fireEvent.change(name, { target: { value: 'Иван Петров' } });
    expect(name.checkValidity()).toBe(true);
  });

  it('shows the university-only box of a thesis text as checked and locked', () => {
    renderForm(<ProjectForm reference={reference} parentId={null} user={student} />);
    fireEvent.click(screen.getByRole('button', { name: 'Добавить ссылку' }));
    fireEvent.change(screen.getByLabelText('Тип ссылки'), { target: { value: 'THESIS_TEXT' } });

    const internal = screen.getByLabelText('Только для вуза') as HTMLInputElement;
    expect(internal.checked).toBe(true);
    expect(internal.disabled).toBe(true);
  });

  it('keeps the input after an expired session and offers sign-in in a new tab', async () => {
    mockFetch({ 'PUT /api/projects/5': { status: 401 } });
    renderForm(<ProjectForm reference={reference} card={makeCard({})} parentId={null} user={student} />);
    fillRussian('Введённое название', 'Введённое описание');

    submit();

    const link = await screen.findByRole('link', { name: 'Войти' });
    expect(link.getAttribute('href')).toBe('/login');
    expect(link.getAttribute('target')).toBe('_blank');
    expect(screen.getByText(/Войдите в систему в новой вкладке/)).toBeTruthy();
    expect((screen.getByLabelText('Название (Русский)') as HTMLInputElement).value).toBe('Введённое название');
    expect((screen.getByLabelText('Аннотация (Русский)') as HTMLTextAreaElement).value).toBe('Введённое описание');
  });
});
