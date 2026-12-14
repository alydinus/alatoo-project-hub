# Quickstart

How to build and run Ala-Too Project Hub locally from a fresh clone.

## Requirements

- JDK 21
- Maven 3.8+
- Node.js 20+
- Docker with Compose v2

## Layout

| Path | What it is |
|---|---|
| `backend/` | Spring Boot 4.1 API, Java 21, Maven |
| `frontend/` | React + TypeScript, Vite |
| `compose.yaml` | PostgreSQL 16 with pgvector |
| `docs/` | specification, design documents, this guide |

## Run

Run each block from the repo root, the backend and the frontend in separate terminals.

Database:

```bash
docker compose up -d db
```

Backend, with demo data and no Google credentials needed:

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Frontend:

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5178. Choose a demo user on the sign-in page; no password is needed.

## Ports

| Service | Port |
|---|---|
| Frontend | 5178 |
| Backend | 8095 |
| PostgreSQL | 5437 |

## Test

Backend tests start their own PostgreSQL container, so Docker must be running:

```bash
cd backend
mvn verify
```

Frontend:

```bash
cd frontend
npm run build
npm test -- --run --maxWorkers=2
```

## Reset the database

This deletes all local data:

```bash
docker compose down -v
docker compose up -d db
```
