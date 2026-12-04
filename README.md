# ChessSense

ChessSense trains chess players to **evaluate positions accurately and to know how much to
trust their own judgement**. For each position the player gives a verdict (White better,
equal, Black better), a confidence between 50 and 100 %, and optionally the calculation line
that supports it. The backend checks the line move by move, compares it with the position's
accepted reference lines, reveals the reference verdict and explanation, and turns every
answer into calibration statistics: are you right as often as you say you are?

## Architecture

```
 Browser ──► Angular 22 SPA ──/api──► Spring Boot 4 (Java 21) ──JDBC──► PostgreSQL 16
            (signals, router,           REST + JWT (HS256)               Flyway V1–V12
             reactive forms,            Swagger / OpenAPI
             chess.js, cm-chessboard)
```

* **Development**: PostgreSQL in Docker (`docker-compose.dev-db.yml`), backend with Maven on
  port 5000, frontend with `ng serve` on port 4200; the Angular dev server proxies `/api` to
  the backend (`frontend/proxy.conf.json`).
* **Deployment**: `docker-compose.yml` runs three containers. nginx in the frontend container
  serves the SPA and forwards `/api` and Swagger to the backend over an internal network; only
  the backend can reach the database.

| Folder | Content |
|---|---|
| `backend/` | Spring Boot API: controllers, services, repositories, entities, DTOs, mappers, security, chess move validation (`chess/`), analytics (`analytics/`), Flyway migrations |
| `frontend/` | Angular application (standalone components, lazy routes, guards, interceptor) |
| `tools/dataset/` | Curated position dataset, engine analysis and the validator that generates the seed migration |
| `tools/seed/` | Older CSV seed generator (superseded) |

## Quick start (development)

```bash
cp .env.example .env                       # set POSTGRES_PASSWORD and JWT_SECRET
docker compose -f docker-compose.dev-db.yml --env-file .env up -d
cd backend && ./mvnw spring-boot:run       # reads ../.env, applies migrations, port 5000
cd frontend && npm ci && npm start         # http://localhost:4200
```

Swagger UI: http://localhost:5000/swagger (OpenAPI JSON: http://localhost:5000/v3/api-docs).
Sign up in the app or call `POST /api/auth/register`, then use the returned token with the
**Authorize** button. Set `ADMIN_EMAIL` and `ADMIN_PASSWORD` in `.env` to create an
administrator at start-up (needed for `/api/admin/**`).

## Full stack with Docker

```bash
cp .env.example .env                       # real secrets!
docker compose up -d --build               # http://localhost:8080, Swagger at /swagger
docker compose down                        # data stays in the "pgdata" volume
```

## Tests

```bash
cd backend && ./mvnw verify                # JUnit + Testcontainers (Docker must be running)
cd frontend && npx ng test --watch=false   # Vitest
python3 -m unittest discover -s tools/dataset   # dataset validator (pip install chess==1.11.2)
```

See `FINALIZATION_GUIDE.md` (delivered with the finalization patches) for step-by-step
verification and `tools/dataset/README.md` for how the positions were selected and verified.

## Key rules

* Reference verdicts, explanations and reference lines are **never** sent before the player's
  answer has been accepted: the player DTOs have no such fields.
* Reference lines belong to the **position** and are shared by all players; a player's line
  belongs to the **evaluation** and never changes the reference data.
* Verdict correctness and line acceptance are stored and shown **separately**.
* Every statistic is computed by the backend from persisted answers (`GET /api/progress`).
