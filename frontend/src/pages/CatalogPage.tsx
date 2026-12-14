import type { FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router';
import { ErrorMessage } from '../components/ErrorMessage';
import { Pager } from '../components/Pager';
import { STATUSES, PROJECT_TYPES, TAG_KINDS } from '../domain';
import { useDraft } from '../useDraft';
import { useFetch } from '../useFetch';
import { useI18n } from '../i18n/useI18n';
import { useMediaQuery } from '../useMediaQuery';
import { pickTranslation } from '../project/text';
import type { Catalog, Lang, Reference, Summary } from '../types';

const FILTER_KEYS = ['q', 'type', 'year', 'programId', 'status', 'tagId', 'supervisor', 'mine'];

function catalogUrl(params: URLSearchParams): string {
  const query = new URLSearchParams();
  for (const key of [...FILTER_KEYS, 'page']) {
    const value = params.get(key);
    if (value) {
      query.set(key, value);
    }
  }
  return `/api/projects?${query}`;
}

function leaderOf(item: Summary): string | null {
  return item.members.find((member) => member.role === 'LEADER')?.fullName ?? null;
}

function supervisorOf(item: Summary): string | null {
  return item.members.find((member) => member.role === 'SUPERVISOR')?.fullName ?? null;
}

export function CatalogPage() {
  const { t, lang } = useI18n();
  const [params, setParams] = useSearchParams();
  const wide = useMediaQuery('(min-width: 800px)');
  const catalog = useFetch<Catalog>(catalogUrl(params));
  const reference = useFetch<Reference>('/api/reference');
  const [search, setSearch] = useDraft(params.get('q') ?? '');
  const [year, setYear] = useDraft(params.get('year') ?? '');
  const [supervisor, setSupervisor] = useDraft(params.get('supervisor') ?? '');

  function clearAll() {
    setSearch('');
    setYear('');
    setSupervisor('');
    setParams(new URLSearchParams());
  }

  function update(changes: Record<string, string | null>) {
    const next = new URLSearchParams(params);
    for (const [key, value] of Object.entries(changes)) {
      if (value) {
        next.set(key, value);
      } else {
        next.delete(key);
      }
    }
    next.delete('page');
    setParams(next);
  }

  function onSearchSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    update({ q: search.trim() || null });
  }

  function onFiltersSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    update({
      year: year.trim() || null,
      supervisor: supervisor.trim() || null,
    });
  }

  function onPage(page: number) {
    const next = new URLSearchParams(params);
    if (page > 0) {
      next.set('page', String(page));
    } else {
      next.delete('page');
    }
    setParams(next);
  }

  const mine = params.get('mine') === 'true';
  const page = Number(params.get('page') ?? 0);

  return (
    <div className="catalog">
      <h1>{mine ? t('catalog.mineTitle') : t('catalog.title')}</h1>
      <details className="filters" open={wide ? true : undefined}>
        <summary>{t('catalog.filters')}</summary>
        <form className="filters__form" onSubmit={onFiltersSubmit}>
          <div className="field">
            <label htmlFor="filter-type">{t('catalog.filter.type')}</label>
            <select
              id="filter-type"
              value={params.get('type') ?? ''}
              onChange={(event) => update({ type: event.target.value || null })}
            >
              <option value="">{t('common.any')}</option>
              {PROJECT_TYPES.map((type) => (
                <option key={type} value={type}>
                  {t(`type.${type}`)}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="filter-year">{t('catalog.filter.year')}</label>
            <input
              id="filter-year"
              name="year"
              type="number"
              inputMode="numeric"
              min={1990}
              max={2100}
              value={year}
              onChange={(event) => setYear(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="filter-program">{t('catalog.filter.program')}</label>
            <select
              id="filter-program"
              value={params.get('programId') ?? ''}
              onChange={(event) => update({ programId: event.target.value || null })}
            >
              <option value="">{t('common.any')}</option>
              {reference.data?.programs.map((program) => (
                <option key={program.id} value={program.id}>
                  {program.name}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="filter-status">{t('catalog.filter.status')}</label>
            <select
              id="filter-status"
              value={params.get('status') ?? ''}
              onChange={(event) => update({ status: event.target.value || null })}
            >
              <option value="">{t('common.any')}</option>
              {STATUSES.map((status) => (
                <option key={status} value={status}>
                  {t(`status.${status}`)}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="filter-tag">{t('catalog.filter.tag')}</label>
            <select
              id="filter-tag"
              value={params.get('tagId') ?? ''}
              onChange={(event) => update({ tagId: event.target.value || null })}
            >
              <option value="">{t('common.any')}</option>
              {TAG_KINDS.flatMap((kind) =>
                (reference.data?.tags ?? [])
                  .filter((tag) => tag.kind === kind)
                  .map((tag) => (
                    <option key={tag.id} value={tag.id}>
                      {tag.name}
                    </option>
                  )),
              )}
            </select>
          </div>
          <div className="field">
            <label htmlFor="filter-supervisor">{t('catalog.filter.supervisor')}</label>
            <input
              id="filter-supervisor"
              name="supervisor"
              type="text"
              value={supervisor}
              onChange={(event) => setSupervisor(event.target.value)}
            />
          </div>
          <div className="filters__actions">
            <button type="submit" className="button button--primary">
              {t('catalog.apply')}
            </button>
            <button type="button" className="button" onClick={clearAll}>
              {t('catalog.clear')}
            </button>
          </div>
        </form>
      </details>

      <section className="results" aria-busy={catalog.loading}>
        <form className="search-form" role="search" onSubmit={onSearchSubmit}>
          <div className="field">
            <label htmlFor="filter-q">{t('catalog.search')}</label>
            <input
              id="filter-q"
              name="q"
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <button type="submit" className="button button--primary">
            {t('catalog.searchButton')}
          </button>
        </form>
        {catalog.loading && <p role="status">{t('common.loading')}</p>}
        {catalog.error !== undefined && <ErrorMessage error={catalog.error} />}
        <p aria-live="polite" className="results__count">
          {catalog.data && t('catalog.found', { total: catalog.data.total })}
        </p>
        {catalog.data && catalog.data.total === 0 && (
          <div className="empty">
            <p>{t('catalog.empty')}</p>
            <button type="button" className="button" onClick={clearAll}>
              {t('catalog.clear')}
            </button>
          </div>
        )}
        {catalog.data && catalog.data.items.length > 0 && (
          <ul className="result-list">
            {catalog.data.items.map((item) => (
              <ResultItem key={item.id} item={item} uiLang={lang} />
            ))}
          </ul>
        )}
        {catalog.data && (
          <Pager page={page} size={catalog.data.size} total={catalog.data.total} onPage={onPage} />
        )}
      </section>
    </div>
  );
}

function ResultItem({ item, uiLang }: { item: Summary; uiLang: Lang }) {
  const { t } = useI18n();
  const shown = pickTranslation(item.translations, uiLang);
  return (
    <li className="result">
      <h2 className="result__title">
        <Link to={`/projects/${item.id}`} lang={shown?.lang}>
          {shown?.title ?? ''}
        </Link>
      </h2>
      {shown && shown.lang !== uiLang && <p className="note">{t('project.shownIn', { language: t(`lang.${shown.lang}`) })}</p>}
      <p className="meta">
        <span>{t(`type.${item.type}`)}</span>
        <span>{t(`status.${item.status}`)}</span>
        <span>{item.year}</span>
      </p>
      <dl className="people">
        <dt>{t('catalog.leader')}</dt>
        <dd>{leaderOf(item) ?? t('project.noLeader')}</dd>
        <dt>{t('catalog.supervisor')}</dt>
        <dd>{supervisorOf(item) ?? t('project.noSupervisor')}</dd>
      </dl>
      {shown && (
        <p className="abstract" lang={shown.lang}>
          {shown.abstract}
        </p>
      )}
      {item.tags.length > 0 && (
        <ul className="tags">
          {item.tags.map((tag) => (
            <li key={tag.id}>{tag.name}</li>
          ))}
        </ul>
      )}
    </li>
  );
}
