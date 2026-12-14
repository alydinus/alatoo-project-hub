import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { api } from '../api';
import { useAuth } from '../auth/authContext';
import { ErrorMessage } from '../components/ErrorMessage';
import { useI18n } from '../i18n/useI18n';
import { useFetch } from '../useFetch';
import type { UserView } from '../types';

export function LoginPage() {
  const { t } = useI18n();
  const { googleSignIn, refresh } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const demo = useFetch<UserView[]>('/api/dev/users');
  const [loginError, setLoginError] = useState<unknown>(null);
  const failed = params.has('error');
  const demoUsers = demo.data ?? [];

  async function signIn(email: string) {
    setLoginError(null);
    try {
      await api.post('/api/dev/login', { email });
      await refresh();
      navigate('/');
    } catch (error) {
      setLoginError(error);
    }
  }

  return (
    <div className="login">
      <h1>{t('login.title')}</h1>
      {failed && (
        <p className="error" role="alert">
          {t('login.failed')}
        </p>
      )}
      {googleSignIn ? (
        <section>
          <p>
            <a className="button button--primary" href="/oauth2/authorization/google">
              {t('login.google')}
            </a>
          </p>
          <p className="hint">{t('login.googleHint')}</p>
        </section>
      ) : (
        demo.error !== undefined && <p>{t('login.noMethods')}</p>
      )}
      {demo.data !== undefined && (
        <section>
          <h2>{t('login.demo')}</h2>
          <p className="hint">{t('login.demoHint')}</p>
          {loginError !== null && <ErrorMessage error={loginError} />}
          <ul className="user-list">
            {demoUsers.map((item) => (
              <li className="user-row" key={item.id}>
                <div>
                  <p className="user-row__name">{item.name}</p>
                  <p className="meta">
                    {item.email} · {t(`role.${item.role}`)}
                  </p>
                </div>
                <button type="button" className="button" onClick={() => void signIn(item.email)}>
                  {t('nav.login')}
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}
      <p>
        <Link to="/">{t('notFound.link')}</Link>
      </p>
    </div>
  );
}
