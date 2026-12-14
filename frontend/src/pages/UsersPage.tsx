import { useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router';
import { api } from '../api';
import { useAuth } from '../auth/authContext';
import { ErrorMessage } from '../components/ErrorMessage';
import { Pager } from '../components/Pager';
import { canManageUsers, FACULTY_ASSIGNABLE_ROLES, ROLES } from '../domain';
import { useI18n } from '../i18n/useI18n';
import { useDraft } from '../useDraft';
import { useFetch } from '../useFetch';
import type { Role, UserPage, UserView } from '../types';

const PAGE_SIZE = 20;

export function UsersPage() {
  const { t } = useI18n();
  const { user, loading: authLoading } = useAuth();
  const [params, setParams] = useSearchParams();
  const [reload, setReload] = useState(0);
  const [message, setMessage] = useState('');
  const [actionError, setActionError] = useState<unknown>(null);
  const [choices, setChoices] = useState<Partial<Record<number, Role>>>({});
  const q = params.get('q') ?? '';
  const [search, setSearch] = useDraft(q);
  const page = Number(params.get('page') ?? 0);
  const allowed = canManageUsers(user?.role);
  const query = new URLSearchParams();
  if (q) {
    query.set('q', q);
  }
  query.set('page', String(page));
  const list = useFetch<UserPage>(allowed ? `/api/users?${query}` : null, reload);
  const roleOptions: Role[] = user?.role === 'ADMIN' ? ROLES : FACULTY_ASSIGNABLE_ROLES;

  if (authLoading) {
    return <p role="status">{t('common.loading')}</p>;
  }
  if (user === null) {
    return <p className="error" role="alert">{t('error.401')}</p>;
  }

  function onSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const term = search.trim();
    setParams(term ? { q: term } : {});
  }

  function onPage(next: number) {
    const updated = new URLSearchParams(params);
    if (next > 0) {
      updated.set('page', String(next));
    } else {
      updated.delete('page');
    }
    setParams(updated);
  }

  async function changeRole(target: UserView, role: Role) {
    setMessage('');
    setActionError(null);
    try {
      const updated = await api.put<UserView>(`/api/users/${target.id}/role`, { role });
      setChoices((current) => ({ ...current, [target.id]: undefined }));
      setMessage(t('users.changed', { name: updated.name }));
      document.getElementById(`role-${target.id}`)?.focus();
      setReload((value) => value + 1);
    } catch (error) {
      setActionError(error);
    }
  }

  return (
    <div className="users">
      <h1>{t('users.title')}</h1>
      {!allowed && <p className="error" role="alert">{t('error.403')}</p>}
      {allowed && (
        <>
          <form className="search-form" role="search" onSubmit={onSearch}>
            <div className="field">
              <label htmlFor="users-q">{t('users.search')}</label>
              <input
                id="users-q"
                name="q"
                type="search"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />
            </div>
            <button type="submit" className="button button--primary">
              {t('users.apply')}
            </button>
          </form>
          <p role="status" className="results__count">
            {message}
          </p>
          {actionError !== null && <ErrorMessage error={actionError} />}
          {list.loading && <p role="status">{t('common.loading')}</p>}
          {list.error !== undefined && <ErrorMessage error={list.error} />}
          {list.data && list.data.items.length === 0 && <p>{t('users.empty')}</p>}
          {list.data && list.data.items.length > 0 && (
            <ul className="user-list">
              {list.data.items.map((item) => {
                const chosen = choices[item.id] ?? item.role;
                return (
                  <li className="user-row" key={item.id}>
                    <div>
                      <p className="user-row__name">{item.name}</p>
                      <p className="meta">{item.email}</p>
                    </div>
                    <select
                      id={`role-${item.id}`}
                      aria-label={t('users.roleOf', { name: item.name })}
                      value={chosen}
                      disabled={item.id === user.id}
                      onChange={(event) => {
                        const role = event.target.value as Role;
                        setChoices((current) => ({ ...current, [item.id]: role }));
                      }}
                    >
                      {roleOptions.map((role) => (
                        <option key={role} value={role}>
                          {t(`role.${role}`)}
                        </option>
                      ))}
                    </select>
                    <button
                      type="button"
                      className="button"
                      disabled={chosen === item.role}
                      onClick={() => void changeRole(item, chosen)}
                    >
                      {t('users.save')}
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
          {list.data && (
            <Pager page={page} size={PAGE_SIZE} total={list.data.total} onPage={onPage} />
          )}
        </>
      )}
    </div>
  );
}
