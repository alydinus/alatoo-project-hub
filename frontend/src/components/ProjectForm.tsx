import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { api } from '../api';
import {
  ATTACHMENT_KINDS,
  creatableTypes,
  FIRST_YEAR,
  initialStatusesFor,
  isModerator,
  LANGS,
  MEMBER_ROLES,
  TAG_KINDS,
  VISIBILITIES,
} from '../domain';
import { useI18n } from '../i18n/useI18n';
import type {
  AttachmentKind,
  Card,
  Lang,
  MemberRole,
  Program,
  ProjectStatus,
  ProjectType,
  ProjectWrite,
  Reference,
  Translations,
  Unit,
  UserView,
  Visibility,
} from '../types';
import { ErrorMessage } from './ErrorMessage';

interface TextDraft {
  title: string;
  abstract: string;
}

interface LinkDraft {
  kind: AttachmentKind;
  url: string;
  internal: boolean;
}

interface MemberDraft {
  fullName: string;
  role: MemberRole;
}

interface ProjectFormProps {
  reference: Reference;
  card?: Card;
  parentId: number | null;
  user: UserView;
}

function draftOf(card: Card | undefined, lang: Lang): TextDraft {
  const translation = card?.translations[lang];
  return { title: translation?.title ?? '', abstract: translation?.abstract ?? '' };
}

function unitName(unit: Unit, lang: Lang): string {
  return { ru: unit.nameRu, ky: unit.nameKy, en: unit.nameEn }[lang];
}

function storedSupervisorName(card: Card | undefined): string {
  return card?.members.find((member) => member.role === 'SUPERVISOR' && member.linked)?.fullName ?? '';
}

export function ProjectForm({ reference, card, parentId, user }: ProjectFormProps) {
  const { t, lang } = useI18n();
  const navigate = useNavigate();
  const moderator = isModerator(user.role);
  const editsMembers = card ? card.canEditMembers : moderator;
  const thisYear = new Date().getFullYear();
  const offeredTypes = creatableTypes(user.role);
  const typeOptions = card && !offeredTypes.includes(card.type) ? [card.type, ...offeredTypes] : offeredTypes;
  const publicLocked = card !== undefined && !card.canMakePublic && card.visibility !== 'PUBLIC';

  const [type, setType] = useState<ProjectType>(card?.type ?? offeredTypes[0] ?? 'THESIS');
  const [year, setYear] = useState(String(card?.year ?? thisYear));
  const [unitId, setUnitId] = useState(card?.unitId ? String(card.unitId) : '');
  const [programId, setProgramId] = useState(card?.programId ? String(card.programId) : '');
  const [visibility, setVisibility] = useState<Visibility>(card?.visibility ?? 'INTERNAL');
  const [publicUnchanged, setPublicUnchanged] = useState(card?.visibility === 'PUBLIC');
  const [consent, setConsent] = useState(false);
  const [supervisorId, setSupervisorId] = useState(card?.supervisorId ? String(card.supervisorId) : '');
  const [tagIds, setTagIds] = useState<number[]>(card?.tags.map((tag) => tag.id) ?? []);
  const [texts, setTexts] = useState<Record<Lang, TextDraft>>(() => ({
    ru: draftOf(card, 'ru'),
    ky: draftOf(card, 'ky'),
    en: draftOf(card, 'en'),
  }));
  const [links, setLinks] = useState<LinkDraft[]>(
    () => card?.attachments.map((attachment) => ({ ...attachment })) ?? [],
  );
  const [members, setMembers] = useState<MemberDraft[]>(() =>
    (card?.members ?? [])
      .filter((member) => !member.linked)
      .map((member): MemberDraft => ({ fullName: member.fullName, role: member.role })),
  );
  const [initialStatus, setInitialStatus] = useState<ProjectStatus | ''>('');
  const [baseVersion] = useState(card?.version);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const typeLocked = card !== undefined && card.status !== 'IDEA';
  const consentNeeded = visibility === 'PUBLIC' && !publicUnchanged;
  const consentRecorded = visibility === 'PUBLIC' && publicUnchanged;
  const anyText = LANGS.some((lang) => texts[lang].title.trim() !== '' || texts[lang].abstract.trim() !== '');
  const unitOptions = reference.units.map((unit) => ({ id: unit.id, label: unitName(unit, lang) }));
  if (card?.unitId != null && !unitOptions.some((unit) => unit.id === card.unitId)) {
    unitOptions.unshift({ id: card.unitId, label: card.unitName[lang] });
  }
  const programOptions: Pick<Program, 'id' | 'unitId' | 'name'>[] = [...reference.programs];
  if (
    card?.unitId != null &&
    card.programId != null &&
    card.programName !== null &&
    !programOptions.some((program) => program.id === card.programId)
  ) {
    programOptions.push({ id: card.programId, unitId: card.unitId, name: card.programName });
  }
  const programs = programOptions.filter((program) => String(program.unitId) === unitId);
  const supervisors = reference.supervisors.map((supervisor) => ({ id: supervisor.id, name: supervisor.name }));
  if (card?.supervisorId && !supervisors.some((supervisor) => supervisor.id === card.supervisorId)) {
    supervisors.unshift({ id: card.supervisorId, name: storedSupervisorName(card) });
  }
  const linkedMembers = card?.members.filter((member) => member.linked) ?? [];

  function requiredField(lang: Lang): boolean {
    const filled = texts[lang].title.trim() !== '' || texts[lang].abstract.trim() !== '';
    return filled || (!anyText && lang === 'ru');
  }

  function markBlank(element: HTMLInputElement | HTMLTextAreaElement) {
    const blank = element.value.length > 0 && element.value.trim() === '';
    element.setCustomValidity(blank ? t('form.blankField') : '');
  }

  function setText(lang: Lang, field: keyof TextDraft, value: string) {
    setTexts((current) => ({ ...current, [lang]: { ...current[lang], [field]: value } }));
  }

  function changeUnit(value: string) {
    setUnitId(value);
    if (!programOptions.some((program) => String(program.unitId) === value && String(program.id) === programId)) {
      setProgramId('');
    }
  }

  function toggleTag(id: number) {
    setTagIds((current) => (current.includes(id) ? current.filter((tag) => tag !== id) : [...current, id]));
  }

  function updateLink(index: number, patch: Partial<LinkDraft>) {
    setLinks((current) => current.map((link, i) => (i === index ? { ...link, ...patch } : link)));
  }

  function updateMember(index: number, patch: Partial<MemberDraft>) {
    setMembers((current) => current.map((member, i) => (i === index ? { ...member, ...patch } : member)));
  }

  function buildBody(): ProjectWrite {
    const translations: Translations = {};
    for (const lang of LANGS) {
      const title = texts[lang].title.trim();
      const abstract = texts[lang].abstract.trim();
      if (title !== '' || abstract !== '') {
        translations[lang] = { title, abstract };
      }
    }
    const body: ProjectWrite = {
      type,
      year: Number(year),
      unitId: Number(unitId),
      programId: programId === '' ? null : Number(programId),
      visibility,
      supervisorId: supervisorId === '' ? null : Number(supervisorId),
      translations,
      tagIds,
      attachments: links.map((link) => ({ kind: link.kind, url: link.url.trim(), internal: link.internal })),
    };
    if (visibility === 'PUBLIC') {
      body.publicConsent = publicUnchanged || consent;
    }
    if (card === undefined && parentId !== null) {
      body.parentProjectId = parentId;
    }
    if (editsMembers) {
      body.members = members.map((member) => ({ fullName: member.fullName.trim(), role: member.role }));
    }
    if (moderator && card === undefined && initialStatus !== '') {
      body.status = initialStatus;
    }
    if (card) {
      body.version = baseVersion;
    }
    return body;
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const body = buildBody();
      const saved = card
        ? await api.put<Card>(`/api/projects/${card.id}`, body)
        : await api.post<Card>('/api/projects', body);
      navigate(`/projects/${saved.id}`);
    } catch (caught) {
      setError(caught);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form className="project-form" onSubmit={(event) => void onSubmit(event)}>
      <h1>{card ? t('form.editTitle') : t('form.newTitle')}</h1>
      {parentId !== null && card === undefined && <p>{t('form.parent', { id: parentId })}</p>}
      {error !== null && <ErrorMessage error={error} />}

      <fieldset className="form-section">
        <legend>{t('form.translations')}</legend>
        {LANGS.map((lang) => (
          <div className="lang-block" key={lang}>
            <p className="lang-name">{t(`lang.${lang}`)}</p>
            <div className="field">
              <label htmlFor={`title-${lang}`}>
                {t('form.title')} ({t(`lang.${lang}`)})
              </label>
              <input
                id={`title-${lang}`}
                lang={lang}
                maxLength={300}
                required={requiredField(lang)}
                value={texts[lang].title}
                onChange={(event) => {
                  markBlank(event.target);
                  setText(lang, 'title', event.target.value);
                }}
              />
            </div>
            <div className="field">
              <label htmlFor={`abstract-${lang}`}>
                {t('form.abstract')} ({t(`lang.${lang}`)})
              </label>
              <textarea
                id={`abstract-${lang}`}
                lang={lang}
                rows={5}
                maxLength={5000}
                required={requiredField(lang)}
                value={texts[lang].abstract}
                onChange={(event) => {
                  markBlank(event.target);
                  setText(lang, 'abstract', event.target.value);
                }}
              />
            </div>
          </div>
        ))}
      </fieldset>

      <div className="form-grid">
        <div className="field">
          <label htmlFor="type">{t('form.type')}</label>
          <select id="type" value={type} disabled={typeLocked} onChange={(event) => setType(event.target.value as ProjectType)}>
            {typeOptions.map((option) => (
              <option key={option} value={option}>
                {t(`type.${option}`)}
              </option>
            ))}
          </select>
          {typeLocked && <p className="hint">{t('form.typeLocked')}</p>}
        </div>

        <div className="field">
          <label htmlFor="year">{t('form.year')}</label>
          <input
            id="year"
            type="number"
            required
            min={FIRST_YEAR}
            max={thisYear + 1}
            value={year}
            onChange={(event) => setYear(event.target.value)}
          />
        </div>

        <div className="field">
          <label htmlFor="unit">{t('form.unit')}</label>
          <select id="unit" required value={unitId} onChange={(event) => changeUnit(event.target.value)}>
            <option value="">{t('common.notSelected')}</option>
            {unitOptions.map((unit) => (
              <option key={unit.id} value={unit.id}>
                {unit.label}
              </option>
            ))}
          </select>
        </div>

        <div className="field">
          <label htmlFor="program">{t('form.program')}</label>
          <select id="program" value={programId} onChange={(event) => setProgramId(event.target.value)}>
            <option value="">{t('common.notSelected')}</option>
            {programs.map((program) => (
              <option key={program.id} value={program.id}>
                {program.name}
              </option>
            ))}
          </select>
        </div>

        <div className="field">
          <label htmlFor="supervisor">{t('form.supervisor')}</label>
          <select id="supervisor" value={supervisorId} onChange={(event) => setSupervisorId(event.target.value)}>
            <option value="">{t('common.notSelected')}</option>
            {supervisors.map((supervisor) => (
              <option key={supervisor.id} value={supervisor.id}>
                {supervisor.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      <fieldset className="form-section">
        <legend>{t('form.visibility')}</legend>
        {VISIBILITIES.map((option) => (
          <label className="choice" key={option}>
            <input
              type="radio"
              name="visibility"
              value={option}
              checked={visibility === option}
              disabled={option === 'PUBLIC' && publicLocked}
              onChange={() => {
                setVisibility(option);
                setPublicUnchanged(false);
                setConsent(false);
              }}
            />
            {t(`visibility.${option}`)}
          </label>
        ))}
        {publicLocked && <p className="hint">{t('form.publicLocked')}</p>}
        {consentNeeded && (
          <label className="choice">
            <input
              type="checkbox"
              name="consent"
              required={consentNeeded}
              checked={consent}
              onChange={(event) => setConsent(event.target.checked)}
            />
            {t('form.consent')}
          </label>
        )}
        {consentRecorded && <p className="hint">{t('form.consentRecorded')}</p>}
      </fieldset>

      {TAG_KINDS.map((kind) => {
        const tags = reference.tags.filter((tag) => tag.kind === kind);
        if (tags.length === 0) {
          return null;
        }
        return (
          <fieldset className="form-section" key={kind}>
            <legend>{t(`tag.kind.${kind}`)}</legend>
            {tags.map((tag) => (
              <label className="choice" key={tag.id}>
                <input type="checkbox" checked={tagIds.includes(tag.id)} onChange={() => toggleTag(tag.id)} />
                {tag.name}
              </label>
            ))}
          </fieldset>
        );
      })}

      <fieldset className="form-section">
        <legend>{t('form.links')}</legend>
        {links.map((link, index) => (
          <div className="row" key={index}>
            <div className="field">
              <label htmlFor={`link-kind-${index}`}>{t('form.linkKind')}</label>
              <select
                id={`link-kind-${index}`}
                value={link.kind}
                onChange={(event) => updateLink(index, { kind: event.target.value as AttachmentKind })}
              >
                {ATTACHMENT_KINDS.map((kind) => (
                  <option key={kind} value={kind}>
                    {t(`attachment.${kind}`)}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor={`link-url-${index}`}>{t('form.linkUrl')}</label>
              <input
                id={`link-url-${index}`}
                type="url"
                pattern="https?://.+"
                title={t('form.linkFormat')}
                required
                value={link.url}
                onChange={(event) => updateLink(index, { url: event.target.value })}
              />
            </div>
            <label className="choice">
              <input
                type="checkbox"
                checked={link.kind === 'THESIS_TEXT' || link.internal}
                disabled={link.kind === 'THESIS_TEXT'}
                onChange={(event) => updateLink(index, { internal: event.target.checked })}
              />
              {t('form.linkInternal')}
            </label>
            <button type="button" className="button" onClick={() => setLinks((current) => current.filter((_, i) => i !== index))}>
              {t('form.removeLink')}
            </button>
          </div>
        ))}
        <button
          type="button"
          className="button"
          onClick={() => setLinks((current) => [...current, { kind: 'GITHUB', url: '', internal: false }])}
        >
          {t('form.addLink')}
        </button>
      </fieldset>

      {editsMembers && (
        <fieldset className="form-section">
          <legend>{t('form.members')}</legend>
          {linkedMembers.length > 0 && (
            <>
              <p className="hint">{t('form.linkedMembers')}</p>
              <ul className="team">
                {linkedMembers.map((member, index) => (
                  <li key={`${member.fullName}-${index}`}>
                    <span>{member.fullName}</span> <span className="meta">{t(`member.${member.role}`)}</span>
                  </li>
                ))}
              </ul>
            </>
          )}
          {members.map((member, index) => (
            <div className="row" key={index}>
              <div className="field">
                <label htmlFor={`member-name-${index}`}>{t('form.memberName')}</label>
                <input
                  id={`member-name-${index}`}
                  required
                  value={member.fullName}
                  onChange={(event) => {
                    markBlank(event.target);
                    updateMember(index, { fullName: event.target.value });
                  }}
                />
              </div>
              <div className="field">
                <label htmlFor={`member-role-${index}`}>{t('form.memberRole')}</label>
                <select
                  id={`member-role-${index}`}
                  value={member.role}
                  onChange={(event) => updateMember(index, { role: event.target.value as MemberDraft['role'] })}
                >
                  {MEMBER_ROLES.map((role) => (
                    <option key={role} value={role}>
                      {t(`member.${role}`)}
                    </option>
                  ))}
                </select>
              </div>
              <button type="button" className="button" onClick={() => setMembers((current) => current.filter((_, i) => i !== index))}>
                {t('form.removeMember')}
              </button>
            </div>
          ))}
          <button
            type="button"
            className="button"
            onClick={() => setMembers((current) => [...current, { fullName: '', role: 'MEMBER' }])}
          >
            {t('form.addMember')}
          </button>
        </fieldset>
      )}

      {moderator && card === undefined && (
        <div className="field">
          <label htmlFor="initial-status">{t('form.initialStatus')}</label>
          <select
            id="initial-status"
            required
            value={initialStatus}
            onChange={(event) => setInitialStatus(event.target.value as ProjectStatus | '')}
          >
            <option value="">{t('common.notSelected')}</option>
            {initialStatusesFor(user.role).map((status) => (
              <option key={status} value={status}>
                {t(`status.${status}`)}
              </option>
            ))}
          </select>
        </div>
      )}

      <div className="button-row">
        <button type="submit" className="button button--primary" disabled={submitting}>
          {t('form.save')}
        </button>
        <Link to={card ? `/projects/${card.id}` : '/'} className="button">
          {t('form.cancel')}
        </Link>
      </div>
    </form>
  );
}
