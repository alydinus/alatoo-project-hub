import { useRef, useState } from 'react';
import { Link, useParams } from 'react-router';
import { api, ApiError } from '../api';
import { useAuth } from '../auth/authContext';
import { ErrorMessage } from '../components/ErrorMessage';
import { LifecycleBar } from '../components/LifecycleBar';
import { useI18n } from '../i18n/useI18n';
import { pickTranslation } from '../project/text';
import { useFetch } from '../useFetch';
import type { Card, ProjectStatus } from '../types';

export function ProjectPage() {
  const { id = '' } = useParams();
  const { user } = useAuth();
  const [reload, setReload] = useState(0);
  const card = useFetch<Card>(`/api/projects/${id}`, reload);
  const { t } = useI18n();

  if (card.loading && !card.data) {
    return <p role="status">{t('common.loading')}</p>;
  }
  if (card.error instanceof ApiError && card.error.status === 404) {
    return <p className="error" role="alert">{t('project.notFound')}</p>;
  }
  if (card.error !== undefined) {
    return <ErrorMessage error={card.error} />;
  }
  if (!card.data) {
    return null;
  }
  return (
    <ProjectView
      card={card.data}
      isStudent={user?.role === 'STUDENT'}
      signedIn={user !== null}
      onChanged={() => setReload((value) => value + 1)}
    />
  );
}

interface ProjectViewProps {
  card: Card;
  isStudent: boolean;
  signedIn: boolean;
  onChanged: () => void;
}

function ProjectView({ card, isStudent, signedIn, onChanged }: ProjectViewProps) {
  const { t, lang: uiLang } = useI18n();
  const shown = pickTranslation(card.translations, uiLang);
  const commentRef = useRef<HTMLTextAreaElement>(null);
  const [comment, setComment] = useState('');
  const [commentMissing, setCommentMissing] = useState(false);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState<unknown>(null);
  const [statusNote, setStatusNote] = useState('');
  const statusRef = useRef<HTMLParagraphElement>(null);
  const hasTransitions = card.allowedTransitions.length > 0;
  const canReturn = card.allowedTransitions.includes('IDEA');

  async function move(target: ProjectStatus) {
    const reason = comment.trim();
    if (target === 'IDEA' && reason === '') {
      setCommentMissing(true);
      commentRef.current?.focus();
      return;
    }
    setCommentMissing(false);
    setBusy(true);
    setActionError(null);
    try {
      await api.post(`/api/projects/${card.id}/status`, {
        status: target,
        comment: reason || null,
        version: card.version,
      });
      setComment('');
      setStatusNote(t('project.statusChanged', { status: t(`status.${target}`) }));
      statusRef.current?.focus();
      onChanged();
    } catch (error) {
      setActionError(error);
    } finally {
      setBusy(false);
    }
  }

  return (
    <article className="project">
      <p className="status-note" role="status" tabIndex={-1} ref={statusRef}>
        {statusNote}
      </p>
      <header className="project__header">
        <p className="meta">
          <span>{t(`type.${card.type}`)}</span>
          <span>{card.year}</span>
          <span>{t(`visibility.${card.visibility}`)}</span>
        </p>
        <h1 lang={shown?.lang}>{shown?.title ?? ''}</h1>
        {shown && shown.lang !== uiLang && <p className="note">{t('project.shownIn', { language: t(`lang.${shown.lang}`) })}</p>}
      </header>

      <LifecycleBar status={card.status} />

      {card.returnComment && (
        <section className="return-note" aria-labelledby="return-heading">
          <h2 id="return-heading">{t('project.returnComment')}</h2>
          <p>{card.returnComment}</p>
        </section>
      )}

      {card.parentProjectId !== null && (
        <p>
          {t('project.continues')} <Link to={`/projects/${card.parentProjectId}`}>{t('project.openParent')}</Link>
        </p>
      )}

      {shown && (
        <section>
          <h2>{t('project.abstract')}</h2>
          <p className="abstract-full" lang={shown.lang}>
            {shown.abstract}
          </p>
        </section>
      )}

      <section>
        <h2>{t('project.team')}</h2>
        <ul className="team">
          {card.members.map((member, index) => (
            <li key={`${member.fullName}-${index}`}>
              <span>{member.fullName}</span> <span className="meta">{t(`member.${member.role}`)}</span>
            </li>
          ))}
        </ul>
      </section>

      {card.tags.length > 0 && (
        <section>
          <h2>{t('project.tags')}</h2>
          <ul className="tags">
            {card.tags.map((tag) => (
              <li key={tag.id}>{tag.name}</li>
            ))}
          </ul>
        </section>
      )}

      {card.attachments.length > 0 && (
        <section>
          <h2>{t('project.links')}</h2>
          <ul className="links">
            {card.attachments.map((attachment) => (
              <li key={`${attachment.kind}-${attachment.url}`}>
                <a href={attachment.url} rel="noopener noreferrer" target="_blank">
                  {t(`attachment.${attachment.kind}`)}
                </a>
                {attachment.internal && <span className="badge">{t('project.internalLink')}</span>}
              </li>
            ))}
          </ul>
        </section>
      )}

      {isStudent && card.status === 'OPEN_FOR_CONTINUATION' && (
        <p>
          <Link to={`/projects/new?parent=${card.id}`} className="button button--primary">
            {t('project.continue')}
          </Link>
        </p>
      )}

      {signedIn && (card.canEdit || hasTransitions) && (
        <section className="actions" aria-labelledby="actions-heading">
          <h2 id="actions-heading">{t('project.actions')}</h2>
          {card.canEdit && (
            <p>
              <Link to={`/projects/${card.id}/edit`} className="button">
                {t('project.edit')}
              </Link>
            </p>
          )}
          {hasTransitions && (
            <div className="actions__transitions">
              <div className="field">
                <label htmlFor="status-comment">{t('project.comment')}</label>
                {canReturn && (
                  <p className="hint" id="status-comment-hint">
                    {t('project.commentHint')}
                  </p>
                )}
                <textarea
                  id="status-comment"
                  ref={commentRef}
                  rows={3}
                  maxLength={1000}
                  value={comment}
                  aria-describedby={canReturn ? 'status-comment-hint' : undefined}
                  aria-invalid={commentMissing}
                  onChange={(event) => setComment(event.target.value)}
                />
                {commentMissing && (
                  <p className="error" role="alert">
                    {t('project.commentRequired')}
                  </p>
                )}
              </div>
              <div className="button-row">
                {card.allowedTransitions.map((target) => (
                  <button
                    key={target}
                    type="button"
                    className={target === 'IDEA' ? 'button button--danger' : 'button button--primary'}
                    disabled={busy}
                    onClick={() => void move(target)}
                  >
                    {t(`action.${target}`)}
                  </button>
                ))}
              </div>
              {actionError !== null && <ErrorMessage error={actionError} />}
            </div>
          )}
        </section>
      )}
    </article>
  );
}
