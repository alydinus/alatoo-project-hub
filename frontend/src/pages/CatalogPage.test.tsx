import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Route, Routes } from 'react-router';
import { describe, expect, it } from 'vitest';
import { renderWithProviders } from '../test/harness';
import { mockFetch, requestsFor } from '../test/fetchMock';
import { CatalogPage } from './CatalogPage';

const reference = { units: [], programs: [], tags: [], supervisors: [] };
const emptyCatalog = { items: [], total: 0, page: 0, size: 20 };

function renderCatalog(path: string) {
  return renderWithProviders(
    <Routes>
      <Route path="/" element={<CatalogPage />} />
    </Routes>,
    path,
  );
}

function requestedUrls(fetch: ReturnType<typeof mockFetch>): string[] {
  return requestsFor(fetch).map((request) => request.url);
}

describe('CatalogPage', () => {
  it('turns the URL filters into the catalog request', async () => {
    const fetch = mockFetch({
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: emptyCatalog },
    });

    renderCatalog('/?type=THESIS&year=2026&status=RECRUITING&page=2');

    await waitFor(() =>
      expect(requestedUrls(fetch)).toContain('/api/projects?type=THESIS&year=2026&status=RECRUITING&page=2'),
    );
  });

  it('the search button above the results applies the query', async () => {
    const fetch = mockFetch({
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: emptyCatalog },
    });
    renderCatalog('/');
    await screen.findByText('Найдено: 0');

    fireEvent.change(screen.getByLabelText('Поиск по названию и аннотации'), { target: { value: 'робот' } });
    fireEvent.click(screen.getByRole('button', { name: 'Искать' }));

    await waitFor(() => expect(requestedUrls(fetch)).toContain('/api/projects?q=%D1%80%D0%BE%D0%B1%D0%BE%D1%82'));
  });

  it('clear filters also empties unapplied search, year and supervisor text', async () => {
    const fetch = mockFetch({
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: emptyCatalog },
    });
    renderCatalog('/?status=RECRUITING');
    await screen.findByText('Найдено: 0');
    fireEvent.change(screen.getByLabelText('Поиск по названию и аннотации'), { target: { value: 'робот' } });
    fireEvent.change(screen.getByLabelText('Год'), { target: { value: '2026' } });
    fireEvent.change(screen.getByLabelText('Имя руководителя'), { target: { value: 'Иванов' } });

    fireEvent.click(screen.getAllByRole('button', { name: 'Сбросить фильтры' })[0]);

    await waitFor(() => expect(requestedUrls(fetch)).toContain('/api/projects?'));
    expect((screen.getByLabelText('Поиск по названию и аннотации') as HTMLInputElement).value).toBe('');
    expect((screen.getByLabelText('Год') as HTMLInputElement).value).toBe('');
    expect((screen.getByLabelText('Имя руководителя') as HTMLInputElement).value).toBe('');
  });

  it('a filter change returns to the first page', async () => {
    const fetch = mockFetch({
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: emptyCatalog },
    });
    renderCatalog('/?status=RECRUITING&page=2');
    await screen.findByText('Найдено: 0');

    fireEvent.change(screen.getByLabelText('Тип'), { target: { value: 'STARTUP' } });

    await waitFor(() =>
      expect(requestedUrls(fetch)).toContain('/api/projects?type=STARTUP&status=RECRUITING'),
    );
  });

  it('keeps focus in the search field after submitting', async () => {
    const fetch = mockFetch({
      'GET /api/reference': { body: reference },
      'GET /api/projects': { body: emptyCatalog },
    });
    renderCatalog('/');
    await screen.findByText('Найдено: 0');
    const search = screen.getByLabelText('Поиск по названию и аннотации') as HTMLInputElement;
    search.focus();

    fireEvent.change(search, { target: { value: 'робот' } });
    fireEvent.submit(search.form as HTMLFormElement);

    await waitFor(() => expect(requestedUrls(fetch)).toContain('/api/projects?q=%D1%80%D0%BE%D0%B1%D0%BE%D1%82'));
    expect(screen.getByLabelText('Поиск по названию и аннотации')).toBe(search);
    expect(document.activeElement).toBe(search);
  });
});
