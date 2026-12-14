CREATE TABLE unit (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type text NOT NULL CHECK (type IN ('FACULTY', 'CENTER')),
    name_ru text NOT NULL,
    name_ky text NOT NULL,
    name_en text NOT NULL,
    active boolean NOT NULL DEFAULT true
);

CREATE TABLE program (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    unit_id bigint NOT NULL REFERENCES unit (id),
    name text NOT NULL,
    level text NOT NULL CHECK (level IN ('BACHELOR', 'MASTER', 'PHD'))
);

CREATE TABLE app_user (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email text NOT NULL UNIQUE CHECK (email = lower(email)),
    full_name text NOT NULL,
    role text NOT NULL CHECK (role IN (
        'STUDENT', 'SUPERVISOR', 'PARTNER', 'FACULTY_MODERATOR', 'INCUBATOR_MANAGER', 'ADMIN'
    )),
    program_id bigint REFERENCES program (id),
    graduation_year integer,
    created_at timestamptz NOT NULL
);

CREATE TABLE project (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type text NOT NULL CHECK (type IN ('THESIS', 'STARTUP', 'RESEARCH', 'PARTNER_TASK')),
    status text NOT NULL CHECK (status IN (
        'IDEA', 'MODERATION', 'RECRUITING', 'IN_PROGRESS', 'DEFENDED',
        'OPEN_FOR_CONTINUATION', 'STARTUP', 'ARCHIVED'
    )),
    year integer NOT NULL,
    unit_id bigint NOT NULL REFERENCES unit (id),
    program_id bigint REFERENCES program (id),
    visibility text NOT NULL CHECK (visibility IN ('PUBLIC', 'INTERNAL', 'HIDDEN')),
    parent_project_id bigint REFERENCES project (id),
    source text NOT NULL CHECK (source IN ('IMPORT', 'MANUAL', 'SUBMISSION')),
    public_consent_at timestamptz,
    created_by bigint NOT NULL REFERENCES app_user (id),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX project_status_idx ON project (status);

CREATE TABLE project_translation (
    project_id bigint NOT NULL REFERENCES project (id),
    lang text NOT NULL CHECK (lang IN ('ru', 'ky', 'en')),
    title text NOT NULL,
    abstract text NOT NULL,
    machine_translated boolean NOT NULL DEFAULT false,
    search tsvector GENERATED ALWAYS AS (
        setweight(to_tsvector(
            CASE lang WHEN 'ru' THEN 'russian'::regconfig WHEN 'en' THEN 'english'::regconfig ELSE 'simple'::regconfig END,
            title), 'A')
        || setweight(to_tsvector(
            CASE lang WHEN 'ru' THEN 'russian'::regconfig WHEN 'en' THEN 'english'::regconfig ELSE 'simple'::regconfig END,
            abstract), 'B')
    ) STORED,
    PRIMARY KEY (project_id, lang)
);

CREATE INDEX project_translation_search_idx ON project_translation USING GIN (search);

CREATE TABLE project_member (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id bigint NOT NULL REFERENCES project (id),
    user_id bigint REFERENCES app_user (id),
    full_name text NOT NULL,
    role text NOT NULL CHECK (role IN ('LEADER', 'MEMBER', 'SUPERVISOR'))
);

CREATE INDEX project_member_project_idx ON project_member (project_id);
CREATE INDEX project_member_user_idx ON project_member (user_id);
CREATE UNIQUE INDEX project_member_one_leader_idx ON project_member (project_id) WHERE role = 'LEADER';
CREATE UNIQUE INDEX project_member_user_once_idx ON project_member (project_id, user_id) WHERE user_id IS NOT NULL;

CREATE TABLE tag (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind text NOT NULL CHECK (kind IN ('DOMAIN', 'TECHNOLOGY', 'SDG')),
    name text NOT NULL,
    CONSTRAINT tag_kind_name_key UNIQUE (kind, name)
);

CREATE TABLE project_tag (
    project_id bigint NOT NULL REFERENCES project (id),
    tag_id bigint NOT NULL REFERENCES tag (id),
    PRIMARY KEY (project_id, tag_id)
);

CREATE INDEX project_tag_tag_idx ON project_tag (tag_id);

CREATE TABLE attachment (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id bigint NOT NULL REFERENCES project (id),
    kind text NOT NULL CHECK (kind IN ('THESIS_TEXT', 'SLIDES', 'GITHUB', 'DEMO', 'VIDEO')),
    url text NOT NULL CHECK (url ~ '^https?://'),
    internal boolean NOT NULL,
    CONSTRAINT attachment_thesis_text_internal_check CHECK (kind <> 'THESIS_TEXT' OR internal)
);

CREATE INDEX attachment_project_idx ON attachment (project_id);

CREATE TABLE audit_log (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id bigint NOT NULL REFERENCES app_user (id),
    action text NOT NULL,
    entity_type text NOT NULL,
    entity_id bigint NOT NULL,
    comment text,
    created_at timestamptz NOT NULL
);

INSERT INTO unit (type, name_ru, name_ky, name_en) VALUES
    ('FACULTY', 'Факультет инженерии и информатики', 'Инженерия жана информатика факультети', 'Faculty of Engineering and Informatics'),
    ('CENTER', '4iC', '4iC', '4iC');
