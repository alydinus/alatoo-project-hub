# Core registry (increment 1)

Goal: a working core for the December 2026 pre-defense. A student submits a project, a moderator approves it, and anyone allowed to see it can find it.

Source: [ТЗ Ala-Too Project Hub](<../sources/ТЗ Ala-Too Project Hub.md>). Items marked **(proposal)** fill a gap in the ТЗ and need the supervisor's confirmation.

## Scope

In: sign-in, roles, project cards, catalog with full-text search and filters, lifecycle and moderation, manual entry by moderators, role management, action log, interface in Russian, Kyrgyz and English.

Later increments: managing units, programs and tags in the admin panel, Excel/PDF import, file upload, embeddings and topic check, chatbot, vacancies and join requests, support pledges, challenge board, notifications, partner invitations, moderation of edits to approved projects, topic confirmation by the supervisor (arrives with the topic check it relies on).

## Roles

Stored role, one per user: `STUDENT`, `SUPERVISOR`, `PARTNER`, `FACULTY_MODERATOR`, `INCUBATOR_MANAGER`, `ADMIN`. A guest has no account. "Project leader" is not a stored role: it is the project member with member role `LEADER`.

**University user** = any signed-in user except `PARTNER`.

**Responsible moderator** of a project:
- `INCUBATOR_MANAGER` if the project type is `STARTUP` or `PARTNER_TASK`, or its status is `STARTUP`;
- `FACULTY_MODERATOR` otherwise;
- `ADMIN` always.

## Requirements

### Sign-in

- **FR-1** Google sign-in accepts only verified accounts whose `hd` claim and email domain are both `alatoo.edu.kg`. The check runs on the backend. An account without a name is refused, so that an email never stands in for a name on a public card.
- **FR-2** The first sign-in creates a user with role `STUDENT`. Later sign-ins keep the existing role.
- **FR-3** In the `dev` profile only, a user can sign in as any seeded user without Google. The endpoint does not exist in other profiles.

### Who sees a project

Published = any status except `IDEA` and `MODERATION`.

- **FR-4** Guests and partners see published projects with visibility `PUBLIC`.
- **FR-5** University users also see published projects with visibility `INTERNAL`.
- **FR-6** Project members with an account and the responsible moderator see the project in every status and visibility, including `HIDDEN`.
- **FR-7** A project the user may not see returns 404, the same as a missing one.
- **FR-8** Attachments marked internal are returned only to university users. Thesis text is always internal in this increment.
- **FR-9** Responses about projects never contain emails.

### Creating and editing

- **FR-10** A student creates a project: status `IDEA`, source `SUBMISSION`, the student becomes `LEADER`.
- **FR-11** A moderator creates a project on behalf of the faculty or 4iC: source `MANUAL`, any initial status except `IDEA` and `MODERATION` (only a student with an account can submit a draft), members entered as plain names. They may only create projects they would be responsible for.
- **FR-12** A project has a title and abstract in at least one of `ru`, `ky`, `en`.
- **FR-13** Visibility `PUBLIC` requires recorded consent to publish the card. The default visibility is `INTERNAL` **(proposal)**. If the leader has an account, only the leader can make the project public; a moderator can do it only for projects without such a leader, such as old theses.
- **FR-14** The leader edits the project in `IDEA`, `RECRUITING` and `IN_PROGRESS`. The responsible moderator edits it in any status. A leader whose account role is `PARTNER` can neither edit the project nor change its status. An edit never changes status, source, parent or a leader who has an account. The type can change only in `IDEA`, so a project cannot switch moderators after approval **(proposal)**. A supervisor already on the project can stay after losing the supervisor role. A project can stay in a unit that has since been deactivated, but new projects cannot be created in one. If someone else saved the project in the meantime, the edit is refused with 409.
- **FR-15** A new project may continue an earlier one through `parentProjectId`. The parent must be visible to the author and have status `OPEN_FOR_CONTINUATION`.

### Lifecycle

- **FR-16** Only these transitions exist. Anything else returns 409; a transition the user may not perform returns 403. The request names the version of the project the user was looking at; if the project has changed since, it returns 409, so nobody approves text they have not seen.

| From | To | Who |
|---|---|---|
| `IDEA` | `MODERATION` | leader |
| `MODERATION` | `RECRUITING` | responsible moderator |
| `MODERATION` | `IDEA` | responsible moderator, comment required **(proposal)** |
| `RECRUITING` | `IN_PROGRESS` | leader or responsible moderator **(proposal)** |
| `IN_PROGRESS` | `DEFENDED` | responsible moderator **(proposal)** |
| `DEFENDED` | `OPEN_FOR_CONTINUATION`, `ARCHIVED` | responsible moderator **(proposal)** |
| `DEFENDED` | `STARTUP` | `INCUBATOR_MANAGER` or `ADMIN` **(proposal)** |

- **FR-23** When a project is returned from moderation, the people who can edit it see the moderator's comment until it is submitted again.
- **FR-17** Project creation, edits, status changes and role changes are written to the action log with actor, time and comment, in the same transaction as the change.

### Catalog

- **FR-18** Full-text search over titles and abstracts in all three languages. Russian and English use stemming; PostgreSQL has no Kyrgyz dictionary, so Kyrgyz matches exact word forms.
- **FR-19** Filters: type, year, program, status, tag, supervisor name. Filters combine with AND.
- **FR-24** A signed-in user can limit the catalog to projects they are a member of.
- **FR-20** Results are paged, 20 per page. With a search query the best match comes first, otherwise the newest project.

### Administration

- **FR-21** `ADMIN` assigns any role. `FACULTY_MODERATOR` may only switch a user between `STUDENT` and `SUPERVISOR`. Nobody changes their own role. A faculty moderator sees only students and supervisors in the user list. The first administrator is set directly in the database during deployment.
- **FR-22** The moderation queue is the catalog filtered by status `MODERATION`, which by FR-6 shows a moderator the projects they are responsible for and any they are a member of.

### Quality targets

- **NFR-1** Search answers within 1 second with 5,000 projects.
- **NFR-2** Backend line coverage is at least 60%, enforced by the build.
- **NFR-3** Every access rule is enforced on the backend.
- **NFR-4** The interface works at 360 px width and by keyboard, with labelled form fields.

## Data

Flyway owns the schema; Hibernate only validates it. Enums are stored as text with a `CHECK` constraint.

| Table | Columns |
|---|---|
| `unit` | id, type (`FACULTY`, `CENTER`), name_ru, name_ky, name_en, active |
| `program` | id, unit_id, name, level (`BACHELOR`, `MASTER`, `PHD`) |
| `app_user` | id, email (unique, lower case), full_name, role, program_id?, graduation_year?, created_at |
| `project` | id, type (`THESIS`, `STARTUP`, `RESEARCH`, `PARTNER_TASK`), status, year, unit_id, program_id?, visibility, parent_project_id?, source (`IMPORT`, `MANUAL`, `SUBMISSION`), public_consent_at?, created_by, created_at, updated_at, version |
| `project_translation` | project_id + lang (key), title, abstract, machine_translated, search (generated `tsvector`, GIN index) |
| `project_member` | id, project_id, user_id?, full_name, role (`LEADER`, `MEMBER`, `SUPERVISOR`) |
| `tag`, `project_tag` | tag: id, kind (`DOMAIN`, `TECHNOLOGY`, `SDG`), name |
| `attachment` | id, project_id, kind (`THESIS_TEXT`, `SLIDES`, `GITHUB`, `DEMO`, `VIDEO`), url (`http`/`https` only), internal |
| `audit_log` | id, actor_id, action, entity_type, entity_id, comment?, created_at |

`?` marks a nullable column. A member without `user_id` is a person with no account, such as the author of an old thesis.

## API

JSON under `/api`, session cookie, CSRF token on every write, errors as `application/problem+json` except 401, which has no body.

| Method and path | Purpose |
|---|---|
| `GET /api/me` | `user` (null for a guest, otherwise id, name, email, role) and `googleSignIn` (whether it is configured) |
| `GET /api/dev/users`, `POST /api/dev/login` | dev profile only |
| `POST /api/logout` | sign out |
| `GET /api/reference` | units, programs, tags, supervisors (id and name only) |
| `GET /api/projects` | catalog: `q`, `type`, `year`, `programId`, `status`, `tagId`, `supervisor`, `mine`, `page` |
| `GET /api/projects/{id}` | card, plus `canEdit`, `canEditMembers`, `canMakePublic`, `allowedTransitions`, `version` and `returnComment` for the current user |
| `POST /api/projects`, `PUT /api/projects/{id}` | create, edit |
| `POST /api/projects/{id}/status` | `{ "status", "comment", "version" }` |
| `GET /api/users` | `q` (name or email), `page`; administrators and faculty moderators |
| `PUT /api/users/{id}/role` | `{ "role" }`; administrators and faculty moderators |

## Design rules

- **One visibility rule.** FR-4 to FR-6 exist once, as an SQL condition. The catalog and the single-card lookup both use it, so they cannot disagree.
- **One transition table.** FR-16 exists once in code. Both the status endpoint and `allowedTransitions` read it.
- The frontend hides what the user cannot do, based on `canEdit`, `allowedTransitions` and, for menus and the new-project form, the user's role. It never decides access itself: the backend checks everything again.

## Acceptance

1. A student signs in, creates a project and submits it. A guest cannot see it.
2. A faculty moderator finds it in the queue and returns it with a comment. The student fixes it and resubmits, and the moderator approves it.
3. A university user finds it by a word from the abstract in a different grammatical form (Russian).
4. A guest sees it only if it is `PUBLIC`, and never sees the thesis text link.
5. A 4iC manager cannot approve a thesis; a faculty moderator cannot approve a startup.
6. `mvn verify` and the frontend build and tests pass from a fresh clone, following the [quickstart](../quickstart.md).
