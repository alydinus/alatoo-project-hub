# 0001. Technology stack

Date: 2026-12-04. Status: accepted, to be confirmed with the supervisor.

## Context

The ТЗ recommends FastAPI and Next.js and allows an alternative if it is justified. About five months remain until the final report. The student must be able to explain, modify and debug the system at the defense.

## Decision

| Layer | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.1 |
| Frontend | React, TypeScript, Vite |
| Database | PostgreSQL 16, with pgvector from the AI increment on |
| Search | PostgreSQL full-text search |
| Deployment | Docker Compose |

## Alternatives

| Option | For | Against |
|---|---|---|
| FastAPI backend | same language as the AI part | the core of this system is access control: eight roles, per-project rights, Google sign-in limited to one domain, and an action log written in the same transaction as each change. Spring Security and Spring transactions cover these in one framework; in FastAPI they are assembled from separate libraries |
| Next.js frontend | server-rendered public pages, better for search engines | a second server to run; the registry's own search matters more than search engines in the MVP |
| Spring Boot 3.5 | more examples available | open-source support ended on 2026-06-30; 4.1 is supported until 2027-07-31, past the defense |
| Meilisearch | typo tolerance | a second data store to keep in sync; the ТЗ itself plans it for later |

## Consequences

- The embedding-model comparison is still done in Python, as separate offline scripts. The backend will call the chosen model over HTTP, so the AI part does not force the backend language.
- Public project pages are rendered in the browser. If search-engine visibility becomes a requirement, this decision is revisited.
