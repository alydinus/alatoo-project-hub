import { Link, useParams, useSearchParams } from 'react-router';
import { useAuth } from '../auth/authContext';
import { ErrorMessage } from '../components/ErrorMessage';
import { ProjectForm } from '../components/ProjectForm';
import { creatableTypes } from '../domain';
import { useI18n } from '../i18n/useI18n';
import { useFetch } from '../useFetch';
import type { Card, Reference } from '../types';

export function ProjectFormPage() {
  const { id } = useParams();
  const [params] = useSearchParams();
  const { t } = useI18n();
  const { user, loading: authLoading } = useAuth();
  const reference = useFetch<Reference>('/api/reference');
  const card = useFetch<Card>(id ? `/api/projects/${id}` : null);
  const parent = params.get('parent');
  const parentId = parent !== null && /^\d+$/.test(parent) ? Number(parent) : null;

  if (authLoading || reference.loading || card.loading) {
    return <p role="status">{t('common.loading')}</p>;
  }
  if (user === null) {
    if (id) {
      return <p className="error" role="alert">{t('error.401')}</p>;
    }
    return (
      <div>
        <p>{t('form.guestNewProject')}</p>
        <p>
          <Link to="/login" className="button button--primary">
            {t('nav.login')}
          </Link>
        </p>
      </div>
    );
  }
  if (!id && creatableTypes(user.role).length === 0) {
    return <p>{t('form.roleCannotCreate')}</p>;
  }
  if (reference.error !== undefined) {
    return <ErrorMessage error={reference.error} />;
  }
  if (card.error !== undefined) {
    return <ErrorMessage error={card.error} />;
  }
  if (card.data && !card.data.canEdit) {
    return <p className="error" role="alert">{t('form.notEditable')}</p>;
  }
  if (!reference.data) {
    return null;
  }
  return <ProjectForm key={id ?? 'new'} reference={reference.data} card={card.data} parentId={parentId} user={user} />;
}
