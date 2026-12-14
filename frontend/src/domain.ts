import type {
  AttachmentKind,
  Lang,
  MemberRole,
  ProjectStatus,
  ProjectType,
  Role,
  TagKind,
  Visibility,
} from './types';

export const LANGS: Lang[] = ['ru', 'ky', 'en'];
export const PROJECT_TYPES: ProjectType[] = ['THESIS', 'STARTUP', 'RESEARCH', 'PARTNER_TASK'];
export const VISIBILITIES: Visibility[] = ['PUBLIC', 'INTERNAL', 'HIDDEN'];
export const STATUSES: ProjectStatus[] = [
  'IDEA',
  'MODERATION',
  'RECRUITING',
  'IN_PROGRESS',
  'DEFENDED',
  'OPEN_FOR_CONTINUATION',
  'STARTUP',
  'ARCHIVED',
];
export const INITIAL_STATUSES: ProjectStatus[] = STATUSES.filter(
  (status) => status !== 'IDEA' && status !== 'MODERATION',
);
export const LIFECYCLE: ProjectStatus[] = ['IDEA', 'MODERATION', 'RECRUITING', 'IN_PROGRESS', 'DEFENDED'];
export const OUTCOMES: ProjectStatus[] = ['OPEN_FOR_CONTINUATION', 'STARTUP', 'ARCHIVED'];
export const ROLES: Role[] = ['STUDENT', 'SUPERVISOR', 'PARTNER', 'FACULTY_MODERATOR', 'INCUBATOR_MANAGER', 'ADMIN'];
const MODERATOR_ROLES: Role[] = ['FACULTY_MODERATOR', 'INCUBATOR_MANAGER', 'ADMIN'];
export const FACULTY_ASSIGNABLE_ROLES: Role[] = ['STUDENT', 'SUPERVISOR'];
export const TAG_KINDS: TagKind[] = ['DOMAIN', 'TECHNOLOGY', 'SDG'];
export const ATTACHMENT_KINDS: AttachmentKind[] = ['THESIS_TEXT', 'SLIDES', 'GITHUB', 'DEMO', 'VIDEO'];
export const MEMBER_ROLES: MemberRole[] = ['LEADER', 'MEMBER', 'SUPERVISOR'];
export const FIRST_YEAR = 1990;

export function isModerator(role: Role | undefined): boolean {
  return role !== undefined && MODERATOR_ROLES.includes(role);
}

export function creatableTypes(role: Role | undefined): ProjectType[] {
  switch (role) {
    case 'STUDENT':
    case 'ADMIN':
      return PROJECT_TYPES;
    case 'FACULTY_MODERATOR':
      return ['THESIS', 'RESEARCH'];
    case 'INCUBATOR_MANAGER':
      return ['STARTUP', 'PARTNER_TASK'];
    default:
      return [];
  }
}

export function initialStatusesFor(role: Role | undefined): ProjectStatus[] {
  return role === 'FACULTY_MODERATOR' ? INITIAL_STATUSES.filter((status) => status !== 'STARTUP') : INITIAL_STATUSES;
}

export function canManageUsers(role: Role | undefined): boolean {
  return role === 'ADMIN' || role === 'FACULTY_MODERATOR';
}
