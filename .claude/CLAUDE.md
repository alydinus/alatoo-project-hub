# Ala-Too Project Hub

A single registry of student projects, startups and theses at Ala-Too International University, for students, supervisors, partners, moderators and outside visitors. It is the user's bachelor diploma project. The first increment, specified in `docs/specs/core-registry.md`, exists in `backend/` and `frontend/`.

Source tags:
- `TZ`: `docs/sources/ТЗ Ala-Too Project Hub.md`, followed by the section name
- `GL`: `docs/sources/Diploma_Guideline_FEI_27Oct2026.pdf`, followed by the section (`A1` = Appendix 1)
- `FR-n`, `NFR-n`: requirement in `docs/specs/core-registry.md`
- `User`: decided by the user, not in the documents
- `Proposed`: chosen by the agent, not yet confirmed by the user or the supervisor. Anything an `FR` adds to the TZ is also `Proposed`.

Labels, checked against the code on 2026-12-04: **Built**, **Partly** (the rule says what is missing), **Later** (no code yet).

## Business rules

### Scope and ownership
1. **Built.** The Faculty of Engineering and Informatics owns academic projects; the 4iC centre owns startups and partners. The code picks the responsible moderator by project type and status, not by unit. (TZ Цели и проблема; FR-6)
2. **Built.** First increment, for the December 2026 pre-defense: sign-in and roles, project cards, catalog with full-text search and filters, moderation of submitted projects, manual entry by moderators. (Proposed)
3. **Later.** Import, AI features, vacancies, support pledges, challenge board; full list under "Scope" in the spec. (Proposed)

### Roles (all from TZ Роли пользователей)
4. **Partly.** Guest (Гость), no sign-in: views public cards and searches. Missing: chatbot. (TZ; FR-4)
5. **Partly.** Student (Студент), Google @alatoo.edu.kg: creates projects. Missing: requests to join teams, skills profile, following projects. (TZ; FR-10)
6. **Partly.** Project leader (Лидер проекта), the student who authored the project: edits it. This is a per-project member role, `LEADER`, not an account role. Missing: vacancies, join requests, news. Until then only the responsible moderator adds team members, as plain names. (TZ; FR-14)
7. **Partly.** Supervisor / mentor (Научный руководитель / ментор), Google @alatoo.edu.kg, role granted by a moderator: sees the projects they supervise in every status. Missing: confirming topics, comments, challenge topics. (TZ; FR-6, FR-21)
8. **Later.** Partner / sponsor (Партнёр / спонсор), invited by 4iC: makes support pledges, posts company challenges, contacts teams. The role exists and sees what a guest sees, but there are no invitations. (TZ; FR-4)
9. **Partly.** Faculty moderator (Модератор факультета), appointed by the administrator: moderates and enters theses and research, switches users between student and supervisor. Missing: import, analytics. (TZ; FR-11, FR-21)
10. **Partly.** 4iC manager (Менеджер 4iC), appointed by the administrator: moderates and enters startups and partner tasks. Missing: partners, support pledges, incubation programme. (TZ; FR-11)
11. **Partly.** Administrator (Администратор): assigns any role except their own, moderates every project. The first one is set directly in the database. Missing: dictionaries, AI settings, backups. (TZ; FR-21)

### Project lifecycle
12. **Built.** Statuses: `IDEA` Идея / тема, `MODERATION` Модерация, `RECRUITING` Набор команды, `IN_PROGRESS` В работе, `DEFENDED` Защищён, `OPEN_FOR_CONTINUATION` Открыт для продолжения, `STARTUP` Стартап в 4iC, `ARCHIVED` Архив. Allowed changes, and who makes them: the FR-16 table. (TZ Функциональные требования; FR-16)
13. **Built.** A continued project is a new project that points to the original through `parent_project_id`; the original keeps its status. (TZ Функциональные требования; FR-15)
14. **Built.** A student's project starts as a draft in `IDEA` and enters the moderation queue when the leader submits it. The TZ sends it to the queue directly. (TZ Админ-панель и импорт; FR-10, FR-16; Proposed)
15. **Later.** The duplicate-topic check shows the top 5 similar past works with a similarity score. It advises the supervisor and never blocks a topic. (TZ ИИ-функции)
16. **Later.** Support pledge statuses: new → approved by 4iC → in progress → completed / rejected (новая → одобрена 4iC → в работе → выполнена / отклонена). (TZ Функциональные требования)

### Visibility and personal data
17. **Built.** Access (RBAC) is enforced on the backend, not only in the UI. (TZ Нефункциональные требования; NFR-3)
18. **Built.** Visibility is public, university only, or hidden (публично / только внутри вуза / скрыто); who sees what: FR-4 to FR-8. New projects are university only unless the author chooses otherwise. Thesis text is always university only; the TZ makes that just the default. (TZ Функциональные требования; FR-8, FR-13; Proposed)
19. **Built.** Student grades and contacts are never shown publicly: grades are not stored, and project responses contain no emails. A public card needs consent, recorded once per project. (TZ Нефункциональные требования; FR-9, FR-13)
20. **Partly.** A guest gets nothing from internal projects, and hidden projects are not disclosed. Search follows this; the chatbot, similar projects and embedding retrieval must use the same rule. (TZ ИИ-функции, Критерии приёмки)
21. **Later.** The chatbot answers only from registry sources, links to the cards, and replies in the language of the question. Dialogs are logged anonymized. (TZ ИИ-функции)
22. **Later.** The "Supported by" (Поддержали) block names a partner only with the partner's consent. (TZ Функциональные требования)
23. **Partly.** Google sign-in accepts only the @alatoo.edu.kg domain. Missing: invite links for external partners. (TZ Нефункциональные требования; FR-1)

### Domain entities
24. **Built.** Unit (подразделение: faculty or centre) exists from day one, so another faculty is a new record, not a schema change. (TZ Модель данных)
25. **Partly.** Title and abstract live in `project_translation`, one row per language (Russian, Kyrgyz, English). The machine-translation flag is a column nothing sets yet. (TZ Модель данных)
26. **Built.** The UI has the same three languages, switchable on any page, with texts in translation files. (TZ Функциональные требования, Нефункциональные требования)
27. **Built.** Project type: thesis, startup, research, partner task. Project source: import, manual, submission. (TZ Функциональные требования, Модель данных)
28. **Built.** Project member role: leader, member, supervisor. (TZ Модель данных)
29. **Later.** Import shows a preview (errors, duplicates, unmatched supervisors), the moderator confirms AI-extracted data and the batch, and a whole batch can be rolled back. (TZ Админ-панель и импорт)
30. **Later.** Money and resources for pledges move outside the system; the MVP has no online payment. (TZ Функциональные требования)
31. **Later.** Taking a challenge (задача биржи) as a thesis topic creates a project from it. (TZ Функциональные требования)
32. **Partly.** The audit log records who changed what and when. Missing: which fields an edit changed, and a screen to read the log. (TZ Админ-панель и импорт; FR-17)

### Measurable targets
33. **Partly.** Search within 1 s (has a test) and first chatbot token within 3 s (later), with up to 5,000 projects. (TZ Нефункциональные требования; NFR-1)
34. **Later.** Duplicate-topic Recall@5 of at least 0.7 on 50+ pairs (threshold to be confirmed with the supervisor); at least three embedding models compared by Recall@5 and MRR. (TZ Критерии приёмки, ИИ-функции)
35. **Later.** Chatbot verified on 30+ questions; usability test with 10+ students and 2+ moderators, SUS calculated. (TZ Критерии приёмки)
36. **Built.** Backend test coverage of at least 60%, including negative-path and authorization tests; `mvn verify` fails below it. Coverage is never the only measure. (TZ Критерии приёмки; GL A1 §8; NFR-2)
37. **Later.** By the defense: running on the university server with real data, and at least the last 3 years of faculty theses loaded through import. (TZ Критерии приёмки)
38. **Later.** Daily backup of database and files; Docker Compose deployment with instructions for the IT department. `compose.yaml` starts only the database. (TZ Нефункциональные требования)

### Diploma constraints
39. Dates: first pre-defense December 2026 (40–50% done), second April 2027 (80–90%), final report upload 10–15 May 2027, defense 1–5 June 2027. (GL §4)
40. AI prompt records for the whole project are a required deliverable. Inference: never delete chat history or session transcripts. (GL §3)
41. Plagiarism plus AI-generated content must stay at or below 30% combined. Inference: thesis text drafted by an agent counts toward the limit, so say so whenever you draft any. (GL §5)
42. AI use must be disclosed: tools, purposes, substantial generated parts, and how they were reviewed. (GL A1 §11)
43. Supervisors check authorship through the GitHub commit history. The user makes all commits and pushes; agents never do. Inference: never rewrite or backdate history. (GL §5; User)
44. The student must be able to explain, modify and debug the system at the defense. Inference: prefer plain code over clever code. (GL A1 §11)
45. The thesis fails if any of these holds: no working end-to-end system; authorship not established; the student cannot explain substantial parts; tutorial or elementary CRUD; critical requirements not verified; cannot be run or reproduced without justification; serious security, privacy, ethics or integrity issues; conclusions without evidence. (GL A1 §12.1)
46. Requirements need unique IDs, priorities and acceptance criteria, traceable to components, features, tests and results. Test names start with the requirement ID (`fr16_...`); the spec has no priorities yet. (GL A1 §4)

### Open questions
All stay open until the supervisor confirms. Where a "Spec:" answer is given, follow it meanwhile. Do not guess the rest; ask the user.
- **Ordo:** the TZ says "Ordo" records support pledges, and never explains the name.
- **Rejection:** no status exists for a project rejected by moderation or abandoned later. Spec: moderation returns it to `IDEA` with a comment; abandoned projects are not covered.
- **Approval:** supervisors confirm topics and moderators moderate, but there is one Moderation status. Spec: the responsible moderator decides alone; topic confirmation comes later.
- **Who moves a project** after moderation is not stated. Spec: FR-16 table.
- **Open for continuation** is a status in the diagram but a mark (отметка) in the requirements. Spec: a status.
- **Entry status** of imported theses and manual entries is not stated. Spec: the moderator picks any status after moderation; import is not covered.
- **Edits and complaints** go to the moderation queue in the TZ. Spec: edits to approved projects go live at once, their moderation comes later; complaints are not covered.
- **Visibility:** who sees hidden projects, and do partners count as "university"? Spec: members and the responsible moderator; partners do not.
- **Consent** for teams and for graduates in imported theses. Spec: the leader decides for the team, or the moderator if the leader has no account.
- **Publishing after the defense:** by FR-13 and FR-14 nobody can make a project public once it is `DEFENDED` if its leader has an account: the leader can no longer edit, and the moderator may not publish.
- **Roles:** multiple roles and per-faculty moderators. Spec: one role per user, `STUDENT` at first sign-in; moderators per faculty are not covered.
- **4iC manager:** may they moderate or manually enter startups? Spec: yes.
- **Pledges** may come from staff and alumni in the text, but only partners have the right and the data field.
- **Missing fields:** the import template has grade and group, and the goals include coursework (курсовые); the data model has none of them.
- **Schedule:** the TZ plans 10 months from the start of work and is dated 13 Nov 2026, but the defense is in June 2027.
- **Guideline:** the thesis category is not recorded (A1 covers Full-Stack); whether the 30% limit covers code is not stated; §3 wants a public repository, A1 §6.1 accepts a private one.

## Architecture
- Java 21 + Spring Boot backend, React + TypeScript (Vite) frontend, PostgreSQL 16 (pgvector from the AI increment), Docker Compose. The TZ recommends FastAPI + Next.js but allows a justified alternative; reasons are in `docs/adr/0001-technology-stack.md`. (Proposed)
- Backend packages under `kg.alatoo.hub`: `project` (cards, catalog, lifecycle), `user` (accounts, roles), `auth` (Google and demo sign-in), `audit`, `config` (security, errors).
- Who sees a project: one SQL condition in `ProjectSearch`, used by the catalog and the single card. Never write a second one.
- Allowed status changes: the table in `Lifecycle`.
- Role rules: `ResponsibleModerator` (who moderates what), `ProjectService` (who edits and publishes), `UserService` (who assigns roles).
- Interface texts: `frontend/src/i18n/{ru,ky,en}.json`; a test fails if their keys differ.
- Planned: one multilingual vector index of abstracts and thesis texts serves all AI features, with the LLM behind an abstraction so an external API and a local model are interchangeable. (TZ ИИ-функции)
- File storage and background jobs are undecided; the TZ suggests MinIO and Redis-backed queues. Attachments are links for now.

## Build & run
Commands: `docs/quickstart.md`. Without the `dev` or `google` profile nobody can sign in.

## Gotchas
- First run in a browser: 2026-12-04, demo data, the submit, return, approve and search scenario. Google sign-in has never been tried with real credentials.
- The `dev` profile adds demo data and lets anyone sign in as any account without a password, the administrator included. Never use it on a server others can reach. Demo accounts use `example.com` addresses, so nobody can take them over through Google sign-in; keep it that way.
- Google sign-in needs the `google` profile with `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`, and has never been tested with real credentials.
- Programs and tags exist only in the demo data. Elsewhere they must be inserted with SQL until the dictionary screens exist.
- Kyrgyz search matches exact word forms only: PostgreSQL has no Kyrgyz dictionary.
- The interface's Kyrgyz texts are machine-written and unchecked.
- `ResponsibleModerator` is repeated in the SQL of `ProjectSearch`. Change both; `ResponsibleModeratorAgreementTest` catches a mismatch.
- The last lines of the TZ `.md` are huge base64 images. Read it with `cut -c1-1500`.
- The guideline rejects "familiarity" as a reason for choosing technology (GL A1 §5), so the stack needs project-specific arguments in the thesis.

## Docs map
- `docs/README.md`: to find any document
- `docs/quickstart.md`: before building, running or testing
- `docs/specs/core-registry.md`: before any work on the first increment
- `docs/adr/`: before changing the stack or the architecture
- `docs/sources/ТЗ Ala-Too Project Hub.md`: before specifying a feature
- `docs/sources/Diploma_Guideline_FEI_27Oct2026.pdf`: before a pre-defense, or when writing thesis or delivery documents
