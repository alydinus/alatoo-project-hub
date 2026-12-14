import { ApiError } from '../api';
import { useI18n } from '../i18n/useI18n';
import { errorKey } from '../errors';

export function ErrorMessage({ error }: { error: unknown }) {
  const { t } = useI18n();
  if (error instanceof ApiError && error.status === 401) {
    return (
      <p className="error" role="alert">
        {t('error.401Hint')}{' '}
        <a href="/login" target="_blank" rel="noopener noreferrer">
          {t('nav.login')}
        </a>
      </p>
    );
  }
  return (
    <p className="error" role="alert">
      {t(errorKey(error))}
    </p>
  );
}
