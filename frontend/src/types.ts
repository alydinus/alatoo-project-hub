export type Role =
  | 'STUDENT'
  | 'SUPERVISOR'
  | 'PARTNER'
  | 'FACULTY_MODERATOR'
  | 'INCUBATOR_MANAGER'
  | 'ADMIN';

export type ProjectStatus =
  | 'IDEA'
  | 'MODERATION'
  | 'RECRUITING'
  | 'IN_PROGRESS'
  | 'DEFENDED'
  | 'OPEN_FOR_CONTINUATION'
  | 'STARTUP'
  | 'ARCHIVED';

export type ProjectType = 'THESIS' | 'STARTUP' | 'RESEARCH' | 'PARTNER_TASK';
export type Visibility = 'PUBLIC' | 'INTERNAL' | 'HIDDEN';
export type Lang = 'ru' | 'ky' | 'en';
export type MemberRole = 'LEADER' | 'MEMBER' | 'SUPERVISOR';
export type TagKind = 'DOMAIN' | 'TECHNOLOGY' | 'SDG';
export type AttachmentKind = 'THESIS_TEXT' | 'SLIDES' | 'GITHUB' | 'DEMO' | 'VIDEO';
export type ProjectSource = 'IMPORT' | 'MANUAL' | 'SUBMISSION';
export type UnitType = 'FACULTY' | 'CENTER';
export type ProgramLevel = 'BACHELOR' | 'MASTER' | 'PHD';

export interface UserView {
  id: number;
  name: string;
  email: string;
  role: Role;
}

export interface Me {
  user: UserView | null;
  googleSignIn: boolean;
}

export interface UserPage {
  items: UserView[];
  total: number;
  page: number;
  size: number;
}

export interface Unit {
  id: number;
  type: UnitType;
  nameRu: string;
  nameKy: string;
  nameEn: string;
}

export interface Program {
  id: number;
  unitId: number;
  name: string;
  level: ProgramLevel;
}

export interface Tag {
  id: number;
  kind: TagKind;
  name: string;
}

export interface SupervisorRef {
  id: number;
  name: string;
}

export interface Reference {
  units: Unit[];
  programs: Program[];
  tags: Tag[];
  supervisors: SupervisorRef[];
}

export interface Translation {
  title: string;
  abstract: string;
}

export type Translations = Partial<Record<Lang, Translation>>;

export interface Member {
  fullName: string;
  role: MemberRole;
}

export interface CardMember extends Member {
  linked: boolean;
}

export interface Attachment {
  kind: AttachmentKind;
  url: string;
  internal: boolean;
}

export interface Summary {
  id: number;
  type: ProjectType;
  status: ProjectStatus;
  year: number;
  visibility: Visibility;
  unitId: number | null;
  programId: number | null;
  translations: Translations;
  members: Member[];
  tags: Tag[];
}

export interface Catalog {
  items: Summary[];
  total: number;
  page: number;
  size: number;
}

export interface Card {
  id: number;
  type: ProjectType;
  status: ProjectStatus;
  year: number;
  visibility: Visibility;
  unitId: number | null;
  programId: number | null;
  unitName: Record<Lang, string>;
  programName: string | null;
  translations: Translations;
  members: CardMember[];
  tags: Tag[];
  source: ProjectSource;
  attachments: Attachment[];
  createdAt: string;
  parentProjectId: number | null;
  supervisorId: number | null;
  version: number;
  updatedAt: string;
  canEdit: boolean;
  canEditMembers: boolean;
  canMakePublic: boolean;
  allowedTransitions: ProjectStatus[];
  returnComment: string | null;
}

export interface ProjectWrite {
  type: ProjectType;
  year: number;
  unitId: number;
  programId: number | null;
  visibility: Visibility;
  publicConsent?: boolean;
  parentProjectId?: number;
  supervisorId: number | null;
  translations: Translations;
  tagIds: number[];
  attachments: Attachment[];
  members?: Member[];
  status?: ProjectStatus;
  version?: number;
}
