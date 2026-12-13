# Implementation Plan – Eventora

> Phase-by-phase checklist generated from `docs/PROJECT_DOCUMENTATION.md` (sections 12–20).
> The specification stays the source of truth for *what* to build; this file says *in what order* and *when it is done*.
> Tick items (`[x]`) as they are finished and update section 21 of the specification at the end of each phase.

---

## How to use this plan

1. Work on one phase at a time, top to bottom. Do not start a phase until the previous phase's **Acceptance** check passes.
2. Before a phase: create the branch (`feature/<module>`), re-read the linked spec sections, and write a 5–10 line summary of the plan in the PR/commit description.
3. Inside a phase, follow the step order. Each step is small enough for one commit (`feat(<module>): ...`).
4. After a phase: run the **Acceptance** demo, tick the boxes, update spec section 21, add any technical choice to `docs/decisions.md`, add a line to `docs/weekly-log.md`, merge to `main`.

### Definition of done (applies to every feature)

- [ ] Flyway migration (new file, never edit an applied one)
- [ ] API: controller → service → repository, DTO records, `@Valid`, standard error JSON
- [ ] Permission + ownership checks in the service; status changes follow section 13 (invalid → 409)
- [ ] Swagger: endpoint visible with summary and request/response schema
- [ ] UI page/component calling the API only through `src/lib/api.ts`
- [ ] Tests: unit tests for business rules, at least one integration test for the happy path + one error path
- [ ] Works with `docker compose up -d` + the three apps running locally
- [ ] Audit log write if the action is an approval, booking, payment, cancellation or refund (from Phase 4 on; see note in Phase 3)

---

## Migration map (adjusted)

The spec's suggested order (section 12) has two problems, so this plan uses the order below. Record both in `docs/decisions.md`.

1. **Seed numbering:** a `V100__seed_templates.sql` applied early would make later `V3…V11` files "older than the latest applied version", and Flyway refuses them by default (`outOfOrder=false`). Seeds therefore take the next free number at the time they are written.
2. **Documents are needed before quotations:** `quotations.file_document_id` references `documents`, and vendors upload quotation files in Phase 3. The `documents` table moves forward to Phase 3; `audit_log` moves to Phase 3 as well, because planner assignment and quotation acceptance are approvals that must be audited (rule 10).

| File | Phase | Contents |
|---|---|---|
| `V1__init.sql` | 0 | users, user_roles *(done)* |
| `V2__google_sign_in.sql` | 1 | users: google_sub, password optional *(done)* |
| `V3__templates_events.sql` | 2 | event_templates, events |
| `V4__seed_wedding_template.sql` | 2 | WEDDING template row |
| `V5__tasks_budget_schedule.sql` | 2 | tasks, budget_items, schedule_items |
| `V6__vendors.sql` | 2 | vendor_profiles, vendor_packages, vendor_availability (unique vendor_id+date) |
| `V7__planners.sql` | 3 | planner_profiles, planner_requests |
| `V8__documents_audit.sql` | 3 | documents, audit_log |
| `V9__quotations.sql` | 3 | quotation_requests, request_messages, quotations |
| `V10__bookings_payments.sql` | 4 | bookings, payments (+ FK vendor_availability.booking_id) |
| `V11__notifications.sql` | 4 | notifications |
| `V12__ai_suggestions.sql` | 5 | ai_suggestions |
| `V13__cancellations.sql` | 6 | cancellations, cancellation_lines |
| `V14__reviews.sql` | 6 | reviews |
| `V15__seed_dj_party_template.sql` | 6 | DJ_PARTY template row |

**Dev-only seed data** (demo planners/vendors/events) lives in `src/main/resources/db/dev/R__dev_seed.sql` (repeatable migration). Only the `dev` profile adds `classpath:db/dev` to `spring.flyway.locations`, so it never runs in staging/production.

---

## Phase 0 – Setup (Sprint 1: 14–27 Dec 2026)

Spec: sections 9, 10, 11, 19.

**Goal:** all three apps run locally, talk to each other, and build in CI.

- [x] Repo structure, `.gitignore`, private GitHub repo
- [x] Docker Compose: PostgreSQL 16 + Redis 7
- [x] Spring Boot skeleton, Flyway `V1__init.sql`, Swagger, `GET /api/v1/health`, SecurityConfig
- [x] Next.js skeleton (Tailwind, shadcn/ui, TanStack Query) + system check page
- [x] FastAPI skeleton with `GET /health`
- [x] CORS backend ↔ frontend
- [x] Copy `CLAUDE.md` to repo root and `PROJECT_DOCUMENTATION.md` to `docs/`; create empty `docs/decisions.md`, `docs/weekly-log.md`, `docs/evaluation/`
- [x] Move hard-coded config to environment variables with local defaults (`DB_URL`, `DB_USER`, `DB_PASSWORD` in `application.yml`; allowed origins from `CORS_ORIGINS`), add `.env.example` files for each app (committed, no secrets)
- [x] GitHub Actions `ci.yml`: three jobs
  - backend: `./mvnw -B verify` (Postgres service container)
  - frontend: `npm ci && npm run lint && npm run build`
  - ai-service: `pip install -r requirements.txt && pytest`
- [x] Add one trivial pytest (`tests/test_health.py`) so the AI job has something to run
- [ ] Figma wireframes for 8 key screens (login, dashboard, create event, event workspace, vendor search, quotation compare, vendor inbox, payments)
- [ ] Start interviews; collect sample quotations into `ai-service/tests/data/quotations/`

> Status (13 Dec 2026): apps verified locally. CI has not run yet (needs a push).

**Acceptance:** home page shows *Backend UP* and *AI UP*; CI green on `main`.

---

## Phase 1 – Authentication & roles (Sprint 2: 28 Dec – 10 Jan)

Spec: sections 4, 8, 14 (Auth), 17. Branch: `feature/auth`.

**Goal:** all four roles can register/log in and land on their own dashboard; the API is protected.

### Backend
1. [x] `common`: `BaseEntity` (`@MappedSuperclass`, id, createdAt, updatedAt, JPA auditing enabled)
2. [x] `common`: `ErrorResponse` record, `GlobalExceptionHandler` (`@RestControllerAdvice`), exceptions `NotFoundException` 404, `ForbiddenException` 403, `InvalidTransitionException` 409, `BadRequestException` 400; map validation errors to 400 with field messages
3. [x] `common`: `PageResponse<T>` record (`content, page, size, totalElements, totalPages`)
4. [x] `users`: `User` entity mapped to existing V1 tables (`users`, `user_roles` as `@ElementCollection` of `Role` enum), `UserRepository`, `UserStatus`
5. [x] `auth`: add jjwt dependency; `JwtService` (sign/verify, access 15 min, refresh 7 days, secret from `JWT_SECRET`)
6. [x] `auth`: `POST /auth/register` (BCrypt, roles CUSTOMER/PLANNER/VENDOR only – ADMIN cannot self-register), `POST /auth/login`, `POST /auth/refresh`, `GET /me`
7. [x] `auth`: `JwtAuthenticationFilter`; SecurityConfig: stateless sessions, public `/auth/**` + health + Swagger, everything else authenticated; `@EnableMethodSecurity` for `@PreAuthorize("hasRole(...)")`
8. [x] `CurrentUser` helper (resolves the logged-in user in services)
9. [x] Dev profile seed: admin user (`DevAdminSeeder`, password from `ADMIN_PASSWORD`)
10. [x] Swagger: bearer-auth security scheme so endpoints can be tried with a token

### Frontend
1. [x] Install React Hook Form + Zod; `src/types/auth.ts`
2. [x] Extend `src/lib/api.ts`: `apiGet/apiPost/apiPut/apiPatch/apiDelete`, attach `Authorization`, on 401 try `/auth/refresh` once, else clear session and go to `/login`; parse standard error JSON
3. [x] `src/lib/auth.ts` + `AuthProvider` context (tokens in memory + localStorage for refresh; document the trade-off in `decisions.md`)
4. [x] `/register` (full name, email, phone, password, role select) and `/login`
5. [x] `/dashboard` redirects by role → `/customer/events`, `/planner/requests`, `/vendor/requests`, `/admin/verifications` (placeholder pages)
6. [x] Protected-route wrapper / layout per role; logout

### Tests
- [x] `AuthService` rules (covered by `AuthIntegrationTest`): register duplicate email → 400/409, wrong password → 401, ADMIN role rejected
- [x] Integration (Spring Boot Test + Testcontainers PostgreSQL): no token → 401, wrong role → 403, valid token → 200; refresh flow
- [x] Add Testcontainers base class reused by later phases

### Docs
- [ ] ERD for all tables (`docs/erd.png`) using the adjusted migration map
- [ ] Requirements summary from first interviews

**Acceptance:** a user of each role registers, logs in, lands on their own dashboard; calling a protected endpoint without a token returns 401, with the wrong role 403.

---

- [x] Google sign-in for login and register (`POST /auth/google`)

## Phase 2 – Event engine & vendor marketplace (Sprints 3–4: 11 Jan – 7 Feb)

Spec: sections 5.1, 5.2, 7, 12, 14 (Templates, Events, Budget, Tasks, Schedule, Vendors), 16. Branches: `feature/events`, `feature/vendors`.

**Goal:** a customer creates a wedding and sees its modules, starter tasks and budget; the customer finds a verified photographer free on the event date.

### 2A – Templates & events (week 1–2)
1. [ ] `V3__templates_events.sql`; `V4__seed_wedding_template.sql` (JSON from spec 5.1)
2. [ ] `templates`: entity (JSONB columns mapped with Hibernate `@JdbcTypeCode(SqlTypes.JSON)` to records), `GET /templates`, `GET /templates/{category}`; admin `POST/PUT /admin/templates` with JSON validation (budget percentages sum to 100)
3. [ ] `events`: enums `EventStatus`, `ManagementMode`; `POST /events` (customer only) — in one transaction: create event (status DRAFT→PLANNING on creation is a decision to record), generate tasks (`due_date = event_date − daysBefore`, `from_template=true`) and budget lines (`planned = budget_total × percent`)
4. [ ] `GET /events` (owned or assigned), `GET /events/{id}`, `PATCH /events/{id}` (core fields + `extra`)
5. [ ] `EventAccessService`: `assertCanView`, `assertCanEdit`, `assertOwner` (owner only for now; assigned planner added in Phase 3)
6. [ ] `EventStatus` transition checker (reused later by bookings/cancellations)

### 2B – Tasks, budget, schedule
7. [ ] `V5__tasks_budget_schedule.sql`
8. [ ] Tasks: `GET/POST /events/{id}/tasks`, `PATCH/DELETE /tasks/{id}`
9. [ ] Budget: `GET/PUT /events/{id}/budget` (planned per line, totals, remaining vs `budget_total`)
10. [ ] Schedule: `GET/POST /events/{id}/schedule`, `PATCH/DELETE /schedule/{id}` (end after start)

### 2C – Vendors
11. [ ] `V6__vendors.sql` (unique `(vendor_id, date)` on availability)
12. [ ] `PUT /vendors/me` (profile), `POST/PUT/DELETE /vendors/me/packages[/{id}]`, `GET/PUT /vendors/me/availability` (vendor can set AVAILABLE/blocked; cannot touch HELD/BOOKED)
13. [ ] `GET /vendors?category=&district=&date=&maxPrice=&page=` — verified only, excludes vendors with HELD/BOOKED on `date`, price filter on cheapest active package
14. [ ] `GET /vendors/{id}` public profile + packages + rating
15. [ ] `admin`: `GET /admin/verifications`, `POST /admin/vendors/{id}/verify`

### Frontend
- [ ] Constants: Sri Lankan districts (25), vendor categories, `formatLKR()` → `Rs. 50,000`, status badge component
- [ ] `/customer/events` list; `/customer/events/new` wizard (category → details → mode)
- [ ] `/events/[id]` workspace: tabs rendered from `template.modules`; Overview, Tasks, Budget, Schedule working; other tabs show "coming soon"
- [ ] `/vendor/profile`, `/vendor/packages`, `/vendor/availability` (month calendar)
- [ ] `/events/[id]/vendors` search with filters (date pre-filled from event); `/vendors/[id]` public profile
- [ ] `/admin/verifications` queue

### Tests
- [ ] Unit: template → event generation (task dates, budget amounts, rounding)
- [ ] Unit: template validation rejects percentages ≠ 100
- [ ] Integration: vendor search filters (unverified hidden, booked date hidden, price filter)
- [ ] Integration: customer A cannot read customer B's event (403/404)

**Acceptance:** customer creates a wedding → workspace shows only wedding modules, starter tasks with due dates and budget lines; search for PHOTOGRAPHY in their district on the event date returns only verified, available photographers.

---

## Phase 3 – Planners & quotations (Sprints 5–6: 8 Feb – 7 Mar)

Spec: sections 5.2, 5.3 (rules 1–3), 6.1–6.2, 8, 13, 14 (Planners, Quotations, Documents). Branches: `feature/planners`, `feature/quotations`.

**Goal:** a customer hires a planner who sees only that event; three vendors quote (one after a more-info question); the customer compares and accepts one.

### 3A – Planners
1. [ ] `V7__planners.sql`
2. [ ] `PUT /planners/me`; `GET /planners?district=&category=&maxFee=` (verified only); `POST /admin/planners/{id}/verify`
3. [ ] `POST /events/{id}/planner-requests` (1–5 planners, owner only)
4. [ ] `GET /planner-requests/inbox` — **anonymised** DTO (category, district, date, budget range, guest count; no customer name/phone) until ACCEPTED (rule 2)
5. [ ] `POST /planner-requests/{id}/proposal` (SENT→PROPOSED)
6. [ ] `POST /planner-requests/{id}/accept` — one transaction: ACCEPTED, set `events.planner_id`, mode SELF→PLANNER, all other requests for the event → DECLINED
7. [ ] Scheduled job: SENT/PROPOSED past `valid_until` → EXPIRED
8. [ ] Extend `EventAccessService` with assigned planner; add `assertCustomerApproval` helper for owner-only actions (rule 1)

### 3B – Documents & audit
9. [ ] `V8__documents_audit.sql`
10. [ ] `documents`: `POST /documents` (multipart; allow PDF/JPEG/PNG, max 10 MB, random storage name under `UPLOAD_DIR`), `GET /documents/{id}` (only parties of the linked event/request)
11. [ ] `common/AuditService.record(action, entityType, entityId, details)`; call it on planner accept and quotation accept/reject

### 3C – Quotations
12. [ ] `V9__quotations.sql`
13. [ ] `POST /events/{id}/quotation-requests` (owner/planner; vendorIds[], serviceCategory, details) → SENT
14. [ ] `GET /quotation-requests/inbox` (vendor) — only the event fields a vendor needs
15. [ ] `POST /quotation-requests/{id}/messages` — vendor question sets MORE_INFO_REQUIRED; owner/planner answer sets back to SENT
16. [ ] `POST /quotation-requests/{id}/quotations` (form fields + optional `documentId`) → request QUOTED; new submission = new version, previous → SUPERSEDED (rule 3)
17. [ ] `GET /events/{id}/quotations/compare?category=` — latest version per vendor in one structure (items, total, inclusions, exclusions, terms, valid until)
18. [ ] `POST /quotations/{id}/accept` (**owner only**) — quotation + request ACCEPTED, other requests in the same category → REJECTED; `POST /quotations/{id}/reject` (owner/planner)
19. [ ] Scheduled job: quotations past `valid_until` → EXPIRED

### Frontend
- [ ] `/planner/profile`, `/planner/requests` (inbox + send proposal)
- [ ] `/events/[id]/planners` (search, send requests, view proposals, accept)
- [ ] `/vendor/requests` (inbox, Q&A thread, submit quote form + file upload)
- [ ] `/events/[id]/quotations` (requests list, Q&A, comparison table, accept/reject; planner sees "Recommend" instead of "Accept")

### Tests
- [ ] Unit: every transition in `PlannerRequestStatus`, `QuotationRequestStatus`, `QuotationStatus`; invalid → 409
- [ ] Unit: versioning (new version supersedes previous; accepted version is binding)
- [ ] Integration: planner sees anonymised request before accept and full event after; non-assigned planner → 403
- [ ] Integration: planner cannot accept a quotation (403); vendor cannot see another vendor's request
- [ ] Integration: file upload rejects wrong type / oversize

**Acceptance:** customer hires a planner who can open only that event; three vendors quote (one after a more-info question); the comparison table shows all three; customer accepts one and the others are rejected; audit log has the accept entries.

---

## Phase 4 – Bookings, payments, dashboard (Sprints 7–8: 8 Mar – 4 Apr) — SAFE POINT

Spec: sections 5.3 (rules 4, 5, 10), 6.1 steps 8–10, 13, 14 (Bookings, Payments, Notifications), 19 (Staging). Branches: `feature/bookings`, `feature/payments`, `feature/dashboard`.

**Goal:** the full flow works end to end **without AI**, deployed on staging. This is the interim demo and the fallback submission if later phases slip.

### 4A – Bookings
1. [ ] `V10__bookings_payments.sql`
2. [ ] `POST /bookings` (owner, from ACCEPTED quotation) — one transaction: insert/lock `vendor_availability` row for (vendor, date); if HELD/BOOKED → 409; set HELD with `hold_expires_at = now + 48h`; booking HELD. Unique constraint is the final guard against races
3. [ ] `POST /bookings/{id}/confirm` (owner) → CONFIRMED, availability BOOKED; first confirmed booking moves event PLANNING→CONFIRMED only if that is the agreed rule (record in decisions)
4. [ ] `GET /events/{id}/bookings`, `GET /vendors/me/bookings`
5. [ ] Scheduled job (`@Scheduled`, every 5 min): expired holds → booking EXPIRED, availability AVAILABLE
6. [ ] Audit: booking created/confirmed/expired

### 4B – Payments & budget actuals
7. [ ] `POST /bookings/{id}/payments` (schedule line: type, amount, due date)
8. [ ] `POST /payments/{id}/mark-paid` (owner/planner record; vendor marks received), `POST /payments/{id}/receipt` (via documents)
9. [ ] `GET /events/{id}/payments/summary` — per booking: agreed, paid, balance; event totals
10. [ ] Paid payments update `budget_items.actual_amount` for the booking's category (through the budget service, not its repository)
11. [ ] Scheduled job: PENDING past due → OVERDUE
12. [ ] Audit: payment recorded / marked paid

### 4C – Dashboard & notifications
13. [ ] `V11__notifications.sql`
14. [ ] `GET /events/{id}/dashboard` — progress % (done tasks + confirmed bookings vs needed vendor categories), upcoming tasks (14 days), alerts (overdue tasks/payments, expiring holds), budget planned vs actual, bookings summary
15. [ ] `NotificationService` (in-app) on: new planner/quotation request, quote received, more-info question, booking confirmed, payment due; `GET /notifications`, `POST /notifications/{id}/read`
16. [ ] Email via SMTP (Mailpit container in Docker Compose for dev) for the same events
17. [ ] `GET /admin/audit-log` (paged, filter by entity)

### Frontend
- [ ] Bookings tab (hold countdown, confirm button for owner); `/vendor/bookings`
- [ ] Payments tab (schedule lines, mark paid, receipt upload, balances)
- [ ] Overview tab = dashboard; notification bell + `/notifications`; `/admin/audit`

### Deployment
- [ ] Dockerfiles for backend, frontend, ai-service
- [ ] Staging: frontend on Vercel; backend + AI + PostgreSQL on Railway/Render; env vars set there (never committed)
- [ ] Staging seed: 1 admin, 3 planners, 20 vendors, 3 sample events

### Tests
- [ ] Integration (Testcontainers): two concurrent `POST /bookings` for the same vendor/date → exactly one succeeds
- [ ] Integration: hold-expiry job releases the date
- [ ] Unit: balance calculations, budget actual update, payment transitions

**Acceptance:** on staging, without AI: create event → hire planner → request quotes → more-info loop → compare → accept → book → confirm → record deposit with receipt → dashboard shows progress, balances and alerts. Interim demo script written in `docs/`.

---

## Phase 5 – AI features (Sprints 9–10: 5 Apr – 2 May)

Spec: sections 15, 14 (AI proxy), 5.3 rule 8. Branches: `feature/ai-extract`, `feature/ai-recommend`, `feature/ai-plan`.

**Goal:** AI fills quotation forms, recommends vendors and drafts a plan — always as suggestions a person confirms.

### AI service
1. [ ] Structure: `routers/`, `services/`, `schemas/`; config from env (`GEMINI_API_KEY`, `LLM_MODEL`, `INTERNAL_API_KEY`); dependency that rejects requests without `X-Internal-Api-Key`
2. [ ] `services/ocr.py`: pdfplumber for digital PDFs, Tesseract for images/scanned PDFs (add Tesseract to the AI Dockerfile)
3. [ ] `services/llm.py`: client with strict JSON schema prompt, timeout, one retry, Pydantic validation
4. [ ] `POST /extract-quotation` → output schema 15.1 or `{status: "NEEDS_MANUAL_ENTRY"}`; strip names/phones/emails from text before sending to the LLM
5. [ ] `services/scoring.py` + `POST /recommend-vendors` — weights from config (0.35/0.25/0.20/0.10/0.10), breakdown per factor, optional one-sentence LLM reason
6. [ ] `POST /plan-event` — start from template percentages; LLM may adjust with reasons; dates computed in code, not by the LLM

### Backend `ai` module
7. [ ] `V12__ai_suggestions.sql`
8. [ ] `AiClient` (RestClient, `AI_SERVICE_URL`, `AI_INTERNAL_KEY`, 20 s timeout); every call stores `ai_suggestions` (input summary without personal data, output, latency, valid)
9. [ ] `POST /ai/quotations/{id}/extract` — returns draft JSON; nothing saved to the quotation
10. [ ] `GET /ai/events/{id}/vendor-recommendations?category=` — backend pre-filters candidates (category, verified, available, price ≤ budget × 1.2), sends only non-personal fields
11. [ ] `POST /ai/events/{id}/plan` + `POST /events/{id}/apply-plan` (separate, user-triggered; updates budget/tasks through their services)
12. [ ] AI down / invalid output → 503 with a clear message; all manual flows unaffected; `accepted` flag set when the user saves

### Frontend
- [ ] Vendor quote form: "Extract with AI" → fields pre-filled and editable → user saves
- [ ] Vendor search: "Recommended for you" top 5 with score breakdown + reason
- [ ] Event Overview: "Generate AI plan" → preview → "Apply" confirmation dialog

### Tests
- [ ] pytest: extraction vs expected JSON for samples in `tests/data/quotations/` (field-level accuracy report), invalid LLM output → retry → NEEDS_MANUAL_ENTRY, missing API key → 401, scoring is deterministic
- [ ] Backend: AI timeout and invalid JSON handled; AI endpoints never change status (assert no state change)

**Acceptance:** uploaded quotation fills the comparison table and is editable before saving; vendor search shows 5 recommendations with reasons; AI plan is applied only after user confirmation; stopping the AI service leaves every flow usable manually.

---

## Phase 6 – Cancellation, reviews, second category (Sprints 11–12: 3 May – 30 May)

Spec: sections 5.3 (rules 6, 7), 6.3, 15.4, 14 (Cancellation, Reviews). Branches: `feature/cancellations`, `feature/reviews`, `feature/dj-party`.

### Cancellations
1. [ ] `V13__cancellations.sql`
2. [ ] `POST /events/{id}/cancellation` (owner → APPROVED directly; planner → REQUESTED, needs owner `POST /cancellations/{id}/approve`)
3. [ ] On approval: one `cancellation_line` per HELD/CONFIRMED booking with amount paid and vendor's cancellation terms
4. [ ] `POST /cancellation-lines/{id}/vendor-charge` (vendor), refund = paid − charge (never negative)
5. [ ] `POST /cancellation-lines/{id}/refund` records a REFUND payment; when all lines done → bookings CANCELLED, availability AVAILABLE, event CANCELLED, cancellation COMPLETED
6. [ ] Audit every step; `/events/[id]/cancel` UI with history timeline

### Missing-info AI
7. [ ] AI `POST /missing-info` (rules per category first; LLM only phrases questions); backend `POST /ai/quotation-requests/{id}/missing-info`; shown as suggestions in the request form and vendor Q&A

### Reviews
8. [ ] `V14__reviews.sql`
9. [ ] `POST /bookings/{id}/review`, `POST /events/{id}/planner-review` (5 criteria) — only owner, only COMPLETED, one per booking/target
10. [ ] `POST /reviews/{id}/response` (target, once, cannot delete), `POST /reviews/{id}/report`; admin moderation
11. [ ] Update `rating_avg` / `rating_count` on profiles; show reviews on `/vendors/[id]`
12. [ ] Event → COMPLETED action (owner, after event date) and booking COMPLETED

### Second category
13. [ ] `V15__seed_dj_party_template.sql` with modules incl. `registration`
14. [ ] Simple registration module (attendee name, count, ticket type) behind the template module flag — no changes to event-engine core code

### Optional
- [ ] WhatsApp notifications (only if a sandbox is available)

### Tests
- [ ] Unit: refund calculation (incl. charge > paid), cancellation transitions, review eligibility
- [ ] Integration: DJ party event created and works through the same endpoints

**Acceptance:** a cancelled event shows correct refund per booking and the full history; a DJ party event works without changes to core engine code.

---

## Phase 7 – Testing, deployment, evaluation (Sprints 13–14: 31 May – 27 Jun)

Spec: sections 18, 22.

- [ ] Coverage gaps closed for all services with business rules
- [ ] Playwright E2E: create event → request quotes → accept → book → record payment
- [ ] Postman collection (success + one error per endpoint) run by Newman in CI
- [ ] OWASP ZAP baseline on staging; fix findings; manual cross-user access checks; file upload validation re-checked
- [ ] Performance smoke test (vendor search, dashboard) with realistic seed data; add indexes via new migration if needed
- [ ] User evaluation with 5–8 users: tasks + timings, WhatsApp vs platform quotation comparison time, SUS, AI extraction accuracy (15–20 quotations), planner rating of recommendations, short interviews
- [ ] Results and raw data in `docs/evaluation/`

**Acceptance:** CI green (unit, integration, Newman, E2E); staging stable; evaluation data collected.

---

## Phase 8 – Improve, document, submit (Sprints 15–16: 28 Jun – 25 Jul)

- [ ] Fix issues from evaluation; list the rest as future work
- [ ] User guide (per role), API docs (Swagger export + Postman), deployment guide
- [ ] Final report, demo video, presentation
- [ ] Code freeze and tagged release

---

## Cross-cutting checklist (keep true in every phase)

- [ ] No entity returned from a controller; DTO records only
- [ ] Customer approves bookings, accepted quotations, extra costs and cancellations, even in PLANNER mode
- [ ] AI never changes state; no personal data sent to the LLM
- [ ] Frontend calls the backend only through `src/lib/api.ts`; never the AI service in production
- [ ] No secrets committed (`.env`, `.env.local`); new env vars added to `.env.example` and spec section 19
- [ ] Scheduled jobs (planner request expiry, quotation expiry, hold expiry, payment overdue, deadline reminders) are idempotent and tested

## Open questions to resolve before the phase that needs them

| Question | Needed by |
|---|---|
| Faculty milestone dates (interim, code review, final) | Phase 1 (adjust sprint dates) |
| Event status on creation: DRAFT or straight to PLANNING? When does it become CONFIRMED? | Phase 2 / Phase 4 |
| Planner fee model (fixed vs % of budget), deposit norms | Phase 3 |
| Typical cancellation charges in Sri Lanka | Phase 6 |
| Payment gateway sandbox availability | Later scope only |
| Final product name | Phase 8 |
