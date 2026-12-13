# CLAUDE.md

Project: AI-Powered Event Planning, Vendor Marketplace & Management Platform for Sri Lanka (IS 3920 individual project).

**Read `docs/PROJECT_DOCUMENTATION.md` first.** It is the full specification: scope, roles, business rules, database, API, AI service, phases and current progress. Work phase by phase using section 20 (or `docs/PLAN.md` once it exists) and tick items off as they are completed.

## Layout

- `frontend/` – Next.js (App Router, `src/`), TypeScript, Tailwind, shadcn/ui, TanStack Query
- `backend/` – Spring Boot 4.x, Java 21, Maven, package `lk.eventora.backend`, modular monolith (one package per module)
- `ai-service/` – Python FastAPI (OCR, PDF text, LLM, scoring); stateless, internal only
- `docs/` – documentation, ERD, decisions, evaluation
- `docker-compose.yml` – PostgreSQL 16 (`eventdb` / `event` / `event123`) and Redis 7

## Run locally

```bash
docker compose up -d
cd backend && ./mvnw spring-boot:run        # :8080, Swagger at /swagger-ui.html
cd ai-service && uvicorn app.main:app --reload --port 8000
cd frontend && npm run dev                   # :3000
```

## Rules

- Schema changes only through new Flyway migrations in `backend/src/main/resources/db/migration/`; never edit an applied migration. `ddl-auto` stays `validate`.
- Controllers → services → repositories. No entities in API responses; use DTOs (records). Validate with `@Valid`.
- Permission and ownership checks belong in services. Status changes must follow the allowed transitions in section 13.
- The customer approves bookings, accepted quotations, extra costs and cancellations, even in PLANNER mode.
- AI never changes state (no booking, payment, cancellation or status change). It returns suggestions that a user confirms. Send no personal data to the LLM.
- Frontend calls the backend only through `src/lib/api.ts`. In production the frontend never calls the AI service directly.
- Each feature is done when it has: migration, API, UI, tests, Swagger docs, and works in Docker Compose.
- Never commit secrets (`.env`, `.env.local`). Use environment variables.
- Keep changes small and focused on the current phase. Before starting a phase, summarise the plan; after finishing, update section 21 (Current progress) in the documentation.
