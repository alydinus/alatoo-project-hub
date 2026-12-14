import { useState } from 'react';
import { Link, Outlet, useNavigate } from 'react-router';
import { api } from '../api';
import { useAuth } from '../auth/authContext';
import { canManageUsers, isModerator, LANGS } from '../domain';
import { useI18n } from '../i18n/useI18n';
import type { Lang } from '../types';

function LanguageSwitch() {
  const { t, lang, setLang } = useI18n();
  return (
    <label className="language-switch">
      <span>{t('header.language')}</span>
      <select value={lang} onChange={(event) => setLang(event.target.value as Lang)}>
        {LANGS.map((code) => (
          <option key={code} value={code}>
            {t(`lang.${code}`)}
          </option>
        ))}
      </select>
    </label>
  );
}

export function Layout() {
  const { t } = useI18n();
  const { user, loading, refresh, forget } = useAuth();
  const navigate = useNavigate();
  const [signOutFailed, setSignOutFailed] = useState(false);

  async function signOut() {
    setSignOutFailed(false);
    try {
      await api.post('/api/logout');
    } catch {
      setSignOutFailed(true);
      return;
    }
    forget();
    navigate('/');
    await refresh().catch(() => undefined);
  }

  return (
    <>
      <a className="skip-link" href="#main">
        {t('skip.link')}
      </a>
      <header className="site-header">
        <div className="site-header__inner">
          <Link to="/" className="brand">
            {t('app.name')}
          </Link>
          <nav aria-label={t('nav.label')}>
            <ul className="nav-list">
              <li>
                <Link to="/">{t('nav.catalog')}</Link>
              </li>
              {(user?.role === 'STUDENT' || user?.role === 'SUPERVISOR') && (
                <li>
                  <Link to="/?mine=true">{t('nav.mine')}</Link>
                </li>
              )}
              {isModerator(user?.role) && (
                <li>
                  <Link to="/?status=MODERATION">{t('nav.moderation')}</Link>
                </li>
              )}
              {(user?.role === 'STUDENT' || isModerator(user?.role)) && (
                <li>
                  <Link to="/projects/new">{t('nav.new')}</Link>
                </li>
              )}
              {canManageUsers(user?.role) && (
                <li>
                  <Link to="/users">{t('nav.users')}</Link>
                </li>
              )}
            </ul>
          </nav>
          <div className="account">
            <LanguageSwitch />
            {user ? (
              <>
                <span>{t('header.signedInAs', { name: user.name })}</span>
                <button type="button" className="button" onClick={() => void signOut()}>
                  {t('nav.logout')}
                </button>
              </>
            ) : (
              <Link to="/login" className="button">
                {t('nav.login')}
              </Link>
            )}
            {signOutFailed && (
              <p className="error" role="alert">
                {t('header.logoutFailed')}
              </p>
            )}
          </div>
        </div>
      </header>
      <main id="main" className="page" tabIndex={-1}>
        {loading ? (
          <p>{t('common.loading')}</p>
        ) : (
          <div key={user ? `user-${user.id}` : 'guest'}>
            <Outlet />
          </div>
        )}
      </main>
    </>
  );
}
