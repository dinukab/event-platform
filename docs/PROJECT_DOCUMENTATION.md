# Event Platform – Full Project Documentation

> AI-Powered Event Planning, Vendor Marketplace & Management Platform for Sri Lanka
> IS 3920 – Individual Project on Business Solutions (8-month build)
> Working name: **Eventora** (not final – used in package names and UI placeholders only)

This document is the single source of truth for building the system. It is written so an AI coding assistant (Claude Code) or a developer can read it and implement the project phase by phase.

---

## Table of contents

1. Project summary
2. Problem and goals
3. Scope (must / should / later)
4. Users and roles
5. Core concepts and business rules
6. End-to-end workflows
7. Feature specification by module
8. Permissions matrix
9. Technology stack and versions
10. System architecture
11. Repository structure
12. Database design
13. Status enums and allowed transitions
14. REST API specification
15. AI service specification
16. Frontend pages and routes
17. Coding conventions
18. Testing strategy
19. Deployment and environments
20. Implementation phases (with tasks and acceptance criteria)
21. Current progress
22. Evaluation plan
23. Risks, assumptions and open questions
24. Glossary

---

## 1. Project summary

A web platform where **customers** (event owners), **event planners** (event handlers) and **vendors** (service providers) plan, coordinate and track an event in one place. AI helps with planning, reading and comparing quotations, recommending vendors and spotting missing information. **People always make the final decisions; AI only suggests.**

The key technical idea is the **Universal Event Engine**: event categories (wedding, DJ party, conference, etc.) are defined as **templates in the database**. When an event is created, its template switches on only the modules that event needs. New event types are added by adding a template, not by writing new code.

**Success test:** a real Sri Lankan event planner can create an event, find vendors, compare quotations, book, track payments and run the event from start to finish using only this platform.

---

## 2. Problem and goals

### Problem

- A Sri Lankan wedding needs ~10 vendors: venue, planner, photographer, decorator, caterer, DJ, cake, invitations, transport, etc.
- Coordination happens over WhatsApp, Facebook, phone calls and word of mouth.
- Results: scattered communication, quotations in different formats that are hard to compare, budgets hard to track (planned vs actual), missed deadlines, and customers with no visibility of progress.
- Existing platforms (Events.LK, Cvent, Planning Pod) cover parts of this. The gap is a simple, local platform that connects customer, planner and vendors in one workflow across event types.

### Aim

Design and develop an AI-assisted, configurable platform that brings customers, event planners and vendors in Sri Lanka together so an event can be planned, coordinated and monitored from one place.

### Objectives

1. **Analyse** – study how planners, customers and vendors coordinate events today (interviews).
2. **Centralise** – one dashboard for event details, vendors, tasks, timeline, budget and payments.
3. **Connect** – vendor marketplace with district-based search, quotation requests and bookings.
4. **Recommend** – suggest vendors using location, price, availability and ratings.
5. **Automate** – AI for budget/checklist planning, quotation extraction and comparison, deadline alerts.
6. **Validate** – role-based security and a pilot/evaluation with real planners.

---

## 3. Scope

### Must have (core – build first)

| Area | Requirement |
|---|---|
| Accounts | Register / login for CUSTOMER, PLANNER, VENDOR, ADMIN; JWT; role-based access |
| Event engine | Create event from a category template; template activates modules, starter tasks and budget categories |
| Management methods | SELF-managed and PLANNER-managed events (same system, different permissions) |
| Planner selection | Customer sends requests to planners → planners send proposals → customer picks one |
| Vendor marketplace | Vendor profile, packages, availability calendar, search by category/district/date/price |
| Quotations | Request → (More Information Required loop) → submit → compare → accept/reject; versions |
| Bookings | Booking from accepted quotation; temporary hold to prevent double booking |
| Budget / tasks / schedule | Planned vs actual budget; task list; event-day schedule (run-sheet) |
| Payment tracking | Deposits, partial and final payments, receipts upload, balances (records, not real money movement) |
| Dashboard | One page per event: progress, alerts, status |
| AI (minimum 2) | Quotation extraction + comparison; vendor recommendation |

### Should have (after core works)

- Cancellation workflow with refund calculation and audit log.
- Verified reviews for planners and vendors.
- AI planning assistant (budget split, checklist, timeline).
- AI missing-information suggestions.
- Email + WhatsApp notifications.
- Second event category (DJ party with simple registration) to prove the engine is generic.

### Later / only if time

- Online payment gateway (test mode), split payments, automatic refunds.
- Full ticketing with seat maps, sponsors, advanced analytics.
- Offline mode, mobile app, dispute resolution.

---

## 4. Users and roles

| Role | Who | Main actions |
|---|---|---|
| CUSTOMER | Event owner (e.g., the couple) | Create event, choose management method, choose planner, approve vendors/quotes/extra costs, track progress, pay, review |
| PLANNER | Freelance planner or event company (event handler) | Profile, receive requests, send proposals, manage assigned events: vendors, quotes, tasks, budget, schedule |
| VENDOR | Service provider (venue, caterer, photographer, decorator, DJ, transport, etc.) | Profile, packages, availability, receive quotation requests, ask for more info, submit quotes, manage bookings |
| ADMIN | Platform team | Verify planners/vendors, manage templates and categories, view audit log, moderate reviews |

- One account can hold **more than one role** (table `user_roles`).
- **Planner and vendor are separate roles**: a planner coordinates the whole event; a vendor provides one service.

---

## 5. Core concepts and business rules

### 5.1 Universal Event Engine

- `event_templates` rows define each category: `modules` (list), `task_templates` (title + days before event), `budget_categories` (name + default percentage), `vendor_categories` (needed services).
- Creating an event copies starter tasks and budget lines from the template.
- Frontend shows only the modules listed for that event (e.g., wedding: guests, seating, catering; DJ party: registration/tickets, artists).
- Category-specific extra fields are stored in `events.extra` (JSONB). Core fields stay in normal columns.

Example template:

```json
{
  "category": "WEDDING",
  "modules": ["vendors", "quotations", "budget", "tasks", "schedule", "guests", "payments", "documents"],
  "budgetCategories": [
    {"name": "Venue", "percent": 25}, {"name": "Catering", "percent": 30},
    {"name": "Photography", "percent": 10}, {"name": "Decoration", "percent": 12},
    {"name": "Music/DJ", "percent": 5}, {"name": "Attire & Beauty", "percent": 8},
    {"name": "Transport", "percent": 4}, {"name": "Other", "percent": 6}
  ],
  "taskTemplates": [
    {"title": "Book venue", "daysBefore": 180},
    {"title": "Book photographer", "daysBefore": 150},
    {"title": "Confirm catering menu", "daysBefore": 60},
    {"title": "Final payments to vendors", "daysBefore": 7}
  ],
  "vendorCategories": ["VENUE", "CATERING", "PHOTOGRAPHY", "DECORATION", "DJ", "TRANSPORT", "CAKE", "INVITATIONS"]
}
```

### 5.2 Management methods

- `events.management_mode` = `SELF` or `PLANNER`.
- SELF: customer does vendor search, quotation requests and booking.
- PLANNER: assigned planner does vendor search, requests and comparison; **customer approves** final vendor selection, quotations, bookings and extra costs.
- A SELF event can switch to PLANNER later (hire a planner). The planner gains access only after the customer accepts their proposal.

### 5.3 Key business rules

1. **Customer control:** booking confirmation, accepting a quotation, extra costs and cancellations need customer approval, even in PLANNER mode.
2. **Planner privacy:** planners may see anonymised open requests (category, district, date, budget range, guest count) but not customer name/phone until the customer accepts their proposal.
3. **Quotation versions:** any change to a submitted quotation creates a new version. Only the version the customer accepted is binding. Price changes after acceptance need new customer approval.
4. **Double-booking prevention:** creating a booking sets vendor availability for that date to `HELD` with `hold_expires_at` (default 48 hours). Confirming sets `BOOKED`. Expired holds are released by a scheduled job. Use a DB transaction + unique constraint on (vendor_id, date) for BOOKED/HELD.
5. **Payments are records:** the platform records payments and receipts; it does **not** hold customer money unless a legally compliant gateway is added later.
6. **Cancellation:** refund per booking = amount paid − cancellation charge (from the vendor's agreed terms). Never promise automatic full refunds. Record who requested, approved and completed each step.
7. **Reviews:** only the customer of a COMPLETED booking/event can review; one review per booking; target can respond but not delete; reviews can be reported to admin.
8. **AI is advisory:** AI never books, pays, cancels or changes any status. It returns suggestions that a human confirms.
9. **Verification:** only ADMIN-verified vendors/planners appear in search results by default.
10. **Audit:** every approval, booking, payment record, cancellation and refund writes to `audit_log`.

---

## 6. End-to-end workflows

### 6.1 Main event flow

1. Customer creates event: category, title, date, district, venue (optional), guest count, total budget.
2. Engine loads template → modules, starter tasks, budget lines created.
3. Customer chooses management mode: SELF or PLANNER.
4. (PLANNER) Customer searches planners → sends requests to 1–5 planners → planners send proposals (fee, message, validity) → customer accepts one → planner assigned; others auto-declined.
5. Customer/planner searches vendors (filters + AI recommendation) → sends quotation requests.
6. Vendor reviews request:
   - Enough details → submits quotation (form and/or PDF/image upload).
   - Missing details → status `MORE_INFO_REQUIRED` + questions; customer/planner answers; vendor then quotes.
7. Quotations compared (AI extracts items/prices from files into the same structure) → planner may recommend → **customer accepts** one quotation per needed service.
8. Booking created from accepted quotation (hold) → confirmed → vendor date BOOKED.
9. Payment plan recorded: deposit, partials, final, due dates; receipts uploaded; balances shown.
10. Event managed on dashboard: tasks, schedule, budget actual vs planned, alerts.
11. Event day → event marked COMPLETED.
12. Customer reviews planner (5 criteria) and each vendor.

### 6.2 Quotation request flow

`DRAFT → SENT → (MORE_INFO_REQUIRED ⇄ SENT) → QUOTED → ACCEPTED | REJECTED | EXPIRED`

### 6.3 Cancellation flow

1. Customer submits cancellation with reason.
2. System lists confirmed bookings, amounts paid, balances and each vendor's cancellation terms.
3. Customer approves (if planner initiated) → planner/customer sends cancellation to each vendor → vendor acknowledges with charge.
4. System calculates refund per booking (paid − charge). Example: paid Rs. 50,000, charge Rs. 10,000 → refund Rs. 40,000.
5. Refunds recorded when processed → bookings CANCELLED → event CANCELLED.
6. Audit log has the full history.

---

## 7. Feature specification by module

Each module lives in its own backend package with controller, service, repository, entities and DTOs.

| Module (package) | Responsibilities |
|---|---|
| `auth` | Register, login, refresh token, JWT filter, password hashing (BCrypt), current user |
| `users` | User entity, roles, profile update |
| `templates` | Event templates CRUD (admin), read for all |
| `events` | Create/read/update events, management mode, event dashboard aggregate |
| `planners` | Planner profiles, search, planner requests and proposals, assignment |
| `vendors` | Vendor profiles, packages, availability calendar, search, verification flag |
| `quotations` | Quotation requests, request messages (more info), quotations with versions, comparison, accept/reject |
| `bookings` | Booking from accepted quotation, hold/confirm/cancel, availability updates, hold-expiry job |
| `payments` | Payment schedule lines, record payment, receipt upload, balances per booking/event |
| `budget` | Budget items per category, planned vs actual |
| `tasks` | Tasks from template + custom, assignment, due dates, status |
| `schedule` | Event-day run-sheet items |
| `cancellations` | Cancellation requests, approvals, refund lines |
| `reviews` | Reviews, responses, reports, rating aggregation |
| `documents` | File upload/download (local storage in dev, S3-compatible later) |
| `notifications` | In-app notifications; email (and WhatsApp later); scheduled deadline reminders |
| `admin` | Verification queue, audit log, moderation |
| `ai` | Backend proxy to AI service (calls FastAPI, validates results, stores suggestions) |
| `common` | Security config, exception handling, base entity, audit helper, pagination |

---

## 8. Permissions matrix

| Action | Customer (owner) | Planner (assigned) | Vendor | Admin |
|---|---|---|---|---|
| Create event | ✅ | – | – | – |
| View event details | ✅ | ✅ | Only what is in their request/booking | ✅ |
| Change management mode / hire planner | ✅ | – | – | – |
| Search vendors, send quotation requests | ✅ | ✅ | – | – |
| Submit quotation / ask for more info | – | – | ✅ (own requests) | – |
| Accept quotation / confirm booking | ✅ | Recommend only | – | – |
| Record payment / upload receipt | ✅ | ✅ | ✅ (mark received) | ✅ |
| Manage tasks, budget, schedule | ✅ | ✅ | – | – |
| Request cancellation | ✅ | ✅ (needs customer approval) | – | – |
| Review planner/vendor | ✅ (completed only) | – | – | Moderate |
| Verify vendors/planners, edit templates | – | – | – | ✅ |

Implement with Spring Security roles plus ownership checks in services (e.g., `eventAccessService.assertCanView(eventId, currentUser)`).

---

## 9. Technology stack and versions

| Layer | Technology |
|---|---|
| Frontend | Next.js (App Router, `src/` dir), TypeScript, Tailwind CSS, shadcn/ui, TanStack Query, React Hook Form + Zod |
| Backend | Java 21, Spring Boot 4.x (Maven), Spring Web, Spring Data JPA, Spring Security + JWT (jjwt), Validation, Flyway, Actuator, Lombok, springdoc-openapi 3.2.0 (Swagger) |
| AI service | Python 3.11+, FastAPI, Uvicorn, Pydantic, pdfplumber, pytesseract (+ Tesseract binary), Google Gemini SDK (`google-genai`) or another LLM |
| Database | PostgreSQL 16 (JSONB for flexible fields) |
| Cache / jobs | Redis 7 (caching, reminder queue) |
| Files | Local disk in dev (`/uploads`), S3-compatible storage later |
| Real-time (later) | WebSockets for live dashboard updates |
| Integrations (later) | Email (SMTP), WhatsApp Business API, Google Maps, local payment gateway |
| DevOps | Docker + Docker Compose, GitHub Actions CI, Vercel (frontend), Railway/Render (backend, AI, DB) |
| Tools | Postman, Swagger UI, DBeaver, Figma, Git/GitHub |

Note: springdoc 3.x is for Spring Boot 4; if Spring Boot 3.x is used instead, use springdoc 2.9.x.

---

## 10. System architecture

```
[Next.js frontend :3000]
        |  REST (JSON, JWT in Authorization header)
        v
[Spring Boot backend :8080]  ---- REST + internal API key ---->  [FastAPI AI service :8000]
   |  modular monolith                                            |  OCR, PDF text, LLM calls
   |-- PostgreSQL :5432 (all business data)                       |  no DB writes, no payments
   |-- Redis :6379 (cache, reminder jobs)
   |-- File storage (uploads)
```

Rules:
- **Backend owns all data and business rules.** Frontend never calls the AI service directly in production.
- **AI service is stateless**: input → JSON output. Backend validates and stores.
- **Modular monolith:** modules talk through service interfaces, never through another module's repository.

---

## 11. Repository structure

```
event-platform/
├── CLAUDE.md                     # short instructions for Claude Code
├── docs/
│   ├── PROJECT_DOCUMENTATION.md  # this file
│   ├── PLAN.md                   # phase-by-phase plan / checklist (generated from section 20)
│   ├── erd.png
│   ├── decisions.md              # one line per technical decision + reason
│   ├── weekly-log.md
│   └── evaluation/
├── docker-compose.yml
├── .github/workflows/ci.yml
├── frontend/
│   ├── .env.local                # NEXT_PUBLIC_API_URL, NEXT_PUBLIC_AI_URL (not committed)
│   └── src/
│       ├── app/                  # routes (see section 16)
│       ├── components/           # ui/ (shadcn) + feature components
│       ├── lib/                  # api.ts, auth.ts, utils
│       ├── hooks/
│       └── types/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/lk/eventora/backend/
│       │   ├── auth/ users/ templates/ events/ planners/ vendors/
│       │   ├── quotations/ bookings/ payments/ budget/ tasks/ schedule/
│       │   ├── cancellations/ reviews/ documents/ notifications/ admin/ ai/
│       │   └── common/           # SecurityConfig, HealthController, GlobalExceptionHandler, BaseEntity
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/     # V1__init.sql, V2__..., never edit old files
│       └── test/java/...
└── ai-service/
    ├── requirements.txt
    ├── .env                      # GEMINI_API_KEY, INTERNAL_API_KEY (not committed)
    ├── app/
    │   ├── main.py
    │   ├── routers/              # quotations.py, recommend.py, plan.py, missing_info.py
    │   ├── services/             # ocr.py, llm.py, scoring.py
    │   └── schemas/              # pydantic models
    └── tests/
        └── data/quotations/      # sample quotation PDFs/images + expected JSON
```

Inside each backend module package:

```
vendors/
├── VendorController.java
├── VendorService.java
├── VendorRepository.java
├── entity/VendorProfile.java, VendorPackage.java, VendorAvailability.java
└── dto/VendorResponse.java, VendorSearchRequest.java, CreatePackageRequest.java
```

---

## 12. Database design

All tables have `id BIGSERIAL PK`, `created_at`, `updated_at` (and `created_by` where useful). Money as `NUMERIC(12,2)` in LKR. Enums stored as `VARCHAR`.

| Table | Columns (main) | Notes |
|---|---|---|
| `users` | email (unique), phone, password_hash, full_name, status | already created in V1 |
| `user_roles` | user_id FK, role | PK (user_id, role); already created in V1 |
| `event_templates` | category (unique), name, modules JSONB, task_templates JSONB, budget_categories JSONB, vendor_categories JSONB, active | seed WEDDING first, DJ_PARTY later |
| `events` | customer_id FK, planner_id FK null, template_id FK, title, event_date, district, venue, guest_count, budget_total, management_mode, status, extra JSONB | |
| `planner_profiles` | user_id FK unique, business_name, description, districts TEXT[], categories TEXT[], experience_years, base_fee, rating_avg, rating_count, verified | |
| `planner_requests` | event_id FK, planner_id FK, status, message, proposal_text, proposed_fee, valid_until | |
| `vendor_profiles` | user_id FK unique, business_name, category, description, districts TEXT[], phone, rating_avg, rating_count, verified | |
| `vendor_packages` | vendor_id FK, name, price, inclusions TEXT, active | |
| `vendor_availability` | vendor_id FK, date, status (AVAILABLE/HELD/BOOKED), hold_expires_at, booking_id | unique (vendor_id, date) |
| `quotation_requests` | event_id FK, vendor_id FK, requested_by FK, service_category, details TEXT, required_date, status | |
| `request_messages` | request_id FK, sender_id FK, message, is_question | more-information Q&A |
| `quotations` | request_id FK, version, total_amount, items JSONB, inclusions, exclusions, terms, valid_until, cancellation_terms, file_document_id FK null, status, ai_extracted BOOLEAN | new row per version |
| `bookings` | event_id FK, vendor_id FK, quotation_id FK, service_category, booking_date, agreed_amount, status, hold_expires_at, cancellation_terms | |
| `payments` | event_id FK, booking_id FK null, payer_id, payee_id, type (DEPOSIT/PARTIAL/FINAL/PLANNER_FEE/REFUND), amount, due_date, paid_at, method, receipt_document_id, status | |
| `budget_items` | event_id FK, category, planned_amount, actual_amount | |
| `tasks` | event_id FK, title, description, assignee_id FK null, due_date, status, from_template BOOLEAN | |
| `schedule_items` | event_id FK, start_time, end_time, activity, vendor_id FK null, notes | |
| `cancellations` | event_id FK, reason, requested_by, approved_by, status, requested_at, approved_at, completed_at | |
| `cancellation_lines` | cancellation_id FK, booking_id FK, amount_paid, cancellation_charge, refund_amount, status | |
| `reviews` | event_id FK, booking_id FK null, reviewer_id, target_user_id, target_type (PLANNER/VENDOR), scores JSONB, overall NUMERIC(2,1), comment, response, reported BOOLEAN | unique (booking_id) or (event_id, target_user_id) |
| `documents` | event_id FK null, owner_id FK, type, file_name, storage_path, content_type, size | |
| `notifications` | user_id FK, type, title, message, link, read_at | |
| `ai_suggestions` | event_id FK, type, input_summary JSONB, output JSONB, accepted BOOLEAN, latency_ms, valid BOOLEAN | for evaluation logging |
| `audit_log` | user_id FK, action, entity_type, entity_id, details JSONB, at | |

Migration order suggestion: V1 users (done) → V2 templates + events → V3 tasks + budget + schedule → V4 vendors → V5 planners → V6 quotations → V7 bookings + payments → V8 documents + notifications + audit → V9 cancellations → V10 reviews → V11 ai_suggestions → seed migrations (`V100__seed_templates.sql`, dev-only seed via profile).

---

## 13. Status enums and allowed transitions

| Enum | Values | Allowed transitions |
|---|---|---|
| `EventStatus` | DRAFT, PLANNING, CONFIRMED, COMPLETED, CANCELLED | DRAFT→PLANNING→CONFIRMED→COMPLETED; any except COMPLETED → CANCELLED |
| `ManagementMode` | SELF, PLANNER | SELF→PLANNER (on planner accept) |
| `PlannerRequestStatus` | SENT, PROPOSED, ACCEPTED, DECLINED, EXPIRED | SENT→PROPOSED→ACCEPTED/DECLINED; SENT/PROPOSED→EXPIRED |
| `QuotationRequestStatus` | DRAFT, SENT, MORE_INFO_REQUIRED, QUOTED, ACCEPTED, REJECTED, EXPIRED | see 6.2 |
| `QuotationStatus` | SUBMITTED, CUSTOMER_REVIEWING, ACCEPTED, REJECTED, SUPERSEDED, EXPIRED | new version → previous SUPERSEDED |
| `BookingStatus` | HELD, CONFIRMED, COMPLETED, CANCELLED, EXPIRED | HELD→CONFIRMED→COMPLETED; HELD→EXPIRED; HELD/CONFIRMED→CANCELLED |
| `PaymentStatus` | PENDING, PAID, OVERDUE, REFUNDED | PENDING→PAID; PENDING→OVERDUE→PAID |
| `TaskStatus` | TODO, IN_PROGRESS, DONE | free movement |
| `CancellationStatus` | REQUESTED, APPROVED, IN_PROGRESS, COMPLETED, REJECTED | |
| `AvailabilityStatus` | AVAILABLE, HELD, BOOKED | |

Transitions are checked in the service layer; invalid transitions return HTTP 409 with a clear message.

---

## 14. REST API specification

Base path: `/api/v1`. JSON. Auth: `Authorization: Bearer <accessToken>`. Errors use one format:

```json
{ "timestamp": "...", "status": 409, "error": "INVALID_TRANSITION", "message": "Booking is not in HELD state", "path": "/api/v1/bookings/12/confirm" }
```

Pagination: `?page=0&size=20&sort=createdAt,desc` → `{ content, page, size, totalElements, totalPages }`.

| Module | Method & path | Who | Purpose |
|---|---|---|---|
| Health | GET `/health` | public | status |
| Auth | POST `/auth/register` | public | body: fullName, email, phone, password, role (CUSTOMER/PLANNER/VENDOR) |
| | POST `/auth/login` | public | returns accessToken (15 min), refreshToken (7 days), user |
| | POST `/auth/refresh` | public | new access token |
| | POST `/auth/google` | public | body: credential (Google ID token), role (new accounts only) |
| | GET `/me` | any | current user + roles |
| Templates | GET `/templates`, GET `/templates/{category}` | any | |
| | POST/PUT `/admin/templates` | admin | |
| Events | POST `/events` | customer | create from template |
| | GET `/events` | any | my events (owner or assigned planner) |
| | GET `/events/{id}` | owner/planner | |
| | PATCH `/events/{id}` | owner/planner | |
| | GET `/events/{id}/dashboard` | owner/planner | progress, alerts, budget summary, bookings, upcoming tasks |
| Planners | GET `/planners?district=&category=&maxFee=` | customer | verified planners |
| | PUT `/planners/me` | planner | profile |
| | POST `/events/{id}/planner-requests` | customer | body: plannerIds[], message |
| | GET `/planner-requests/inbox` | planner | |
| | POST `/planner-requests/{id}/proposal` | planner | proposalText, proposedFee, validUntil |
| | POST `/planner-requests/{id}/accept` | customer | assigns planner, declines others |
| Vendors | GET `/vendors?category=&district=&date=&maxPrice=` | customer/planner | verified + available |
| | GET `/vendors/{id}` | any | profile + packages + rating |
| | PUT `/vendors/me` | vendor | |
| | POST/PUT/DELETE `/vendors/me/packages[/{id}]` | vendor | |
| | GET/PUT `/vendors/me/availability` | vendor | dates |
| Quotations | POST `/events/{id}/quotation-requests` | owner/planner | vendorIds[], serviceCategory, details |
| | GET `/quotation-requests/inbox` | vendor | |
| | POST `/quotation-requests/{id}/messages` | vendor/owner/planner | Q&A; vendor question sets MORE_INFO_REQUIRED |
| | POST `/quotation-requests/{id}/quotations` | vendor | form fields and/or file (multipart) |
| | GET `/events/{id}/quotations/compare?category=` | owner/planner | side-by-side |
| | POST `/quotations/{id}/accept` | owner | |
| | POST `/quotations/{id}/reject` | owner/planner | |
| Bookings | POST `/bookings` | owner | from accepted quotationId → HELD |
| | POST `/bookings/{id}/confirm` | owner | → CONFIRMED |
| | GET `/events/{id}/bookings` | owner/planner | |
| | GET `/vendors/me/bookings` | vendor | |
| Payments | POST `/bookings/{id}/payments` | owner/planner | schedule line or record |
| | POST `/payments/{id}/mark-paid` | owner/planner/vendor | |
| | POST `/payments/{id}/receipt` | any party | multipart |
| | GET `/events/{id}/payments/summary` | owner/planner | totals, balances per booking |
| Budget | GET/PUT `/events/{id}/budget` | owner/planner | |
| Tasks | GET/POST `/events/{id}/tasks`, PATCH/DELETE `/tasks/{id}` | owner/planner | |
| Schedule | GET/POST `/events/{id}/schedule`, PATCH/DELETE `/schedule/{id}` | owner/planner | |
| Documents | POST `/documents` (multipart), GET `/documents/{id}` | parties | |
| Cancellation | POST `/events/{id}/cancellation` | owner/planner | |
| | POST `/cancellations/{id}/approve` | owner | |
| | POST `/cancellation-lines/{id}/vendor-charge` | vendor | |
| | POST `/cancellation-lines/{id}/refund` | owner/planner | record refund |
| Reviews | POST `/bookings/{id}/review`, POST `/events/{id}/planner-review` | owner | |
| | POST `/reviews/{id}/response` | target | |
| | POST `/reviews/{id}/report` | any | |
| Notifications | GET `/notifications`, POST `/notifications/{id}/read` | any | |
| Admin | GET `/admin/verifications`, POST `/admin/vendors/{id}/verify`, POST `/admin/planners/{id}/verify`, GET `/admin/audit-log` | admin | |
| AI (proxy) | POST `/ai/quotations/{id}/extract` | owner/planner/vendor | returns extracted JSON for review |
| | GET `/ai/events/{id}/vendor-recommendations?category=` | owner/planner | top 5 + scores + reasons |
| | POST `/ai/events/{id}/plan` | owner/planner | budget split, checklist, timeline |
| | POST `/ai/quotation-requests/{id}/missing-info` | vendor/owner | suggested questions |

---

## 15. AI service specification

Internal only. Every request needs header `X-Internal-Api-Key`. All responses are validated by Pydantic and again by the backend.

### 15.1 `POST /extract-quotation`

Input: `{ "fileUrl" | "fileBase64", "contentType", "serviceCategory", "eventContext": { "guestCount", "date" } }`

Steps: digital PDF → `pdfplumber` text; image/scanned PDF → Tesseract OCR; text → LLM with strict JSON schema prompt; validate; retry once; else `{ "status": "NEEDS_MANUAL_ENTRY" }`.

Output schema:

```json
{
  "status": "OK",
  "vendorName": "string|null",
  "items": [{ "name": "string", "quantity": 1, "unitPrice": 0, "total": 0 }],
  "grandTotal": 0,
  "currency": "LKR",
  "inclusions": ["string"],
  "exclusions": ["string"],
  "validUntil": "YYYY-MM-DD|null",
  "paymentTerms": "string|null",
  "cancellationTerms": "string|null",
  "confidence": 0.0
}
```

The user always reviews/edits before saving.

### 15.2 `POST /recommend-vendors`

Input: event (category, district, date, budget for category, guest count) + candidate vendors (already filtered by backend: category, verified, available, price ≤ budget × 1.2).

Weighted score (weights in config, explainable):

| Factor | Weight |
|---|---|
| Price fit (closeness to category budget) | 0.35 |
| Rating (avg × confidence by count) | 0.25 |
| District match / distance | 0.20 |
| Completed bookings on platform | 0.10 |
| Response speed (avg hours to quote) | 0.10 |

Output: top 5 `{ vendorId, score, breakdown: {...}, reason }`. `reason` optionally written by LLM in one sentence.

### 15.3 `POST /plan-event`

Input: category, guestCount, budgetTotal, district, eventDate, template defaults.
Output: `{ budgetSplit: [{category, amount, percent}], checklist: [{title, dueDate}], timeline: [{phase, from, to}], notes }`. Starts from template percentages; LLM may adjust with reasons.

### 15.4 `POST /missing-info`

Input: serviceCategory + request details. Rules first (required fields per category, e.g., CATERING: guest count, menu type, serving style, date, venue; PHOTOGRAPHY: hours, album, locations). LLM only phrases polite questions.
Output: `{ missingFields: [...], suggestedQuestions: [...] }`.

### 15.5 AI safety rules

- No personal data to the LLM (no names, phones, emails) – only items, prices, categories, counts.
- AI never changes state. Backend stores outputs in `ai_suggestions` with `accepted` flag.
- Log latency, validity and acceptance for the evaluation chapter.
- If the AI service is down, every flow still works manually.

---

## 16. Frontend pages and routes

| Route | Role | Page |
|---|---|---|
| `/` | public | landing (later), system check (now) |
| `/login`, `/register` | public | auth forms; register chooses role |
| `/dashboard` | any | redirects by role |
| `/customer/events` | customer | my events list |
| `/customer/events/new` | customer | create event wizard (category → details → mode) |
| `/events/[id]` | owner/planner | event workspace: tabs shown from template modules (Overview, Vendors, Quotations, Bookings, Budget, Payments, Tasks, Schedule, Documents) |
| `/events/[id]/planners` | customer | find/request planners, view proposals |
| `/events/[id]/vendors` | owner/planner | search + AI recommendations, send requests |
| `/events/[id]/quotations` | owner/planner | requests, Q&A, comparison table, accept |
| `/events/[id]/cancel` | owner | cancellation flow |
| `/planner/requests` | planner | inbox + proposals |
| `/planner/profile` | planner | |
| `/vendor/requests` | vendor | quotation inbox, Q&A, submit quote (upload + AI extract) |
| `/vendor/bookings` | vendor | |
| `/vendor/profile`, `/vendor/packages`, `/vendor/availability` | vendor | |
| `/vendors/[id]` | any | public vendor profile + reviews |
| `/admin/verifications`, `/admin/templates`, `/admin/audit` | admin | |
| `/notifications` | any | |

UI rules: shadcn/ui components, mobile-friendly, clear status badges, LKR formatting (`Rs. 50,000`), Sri Lankan districts list as a constant.

---

## 17. Coding conventions

### Backend (Spring Boot)

- Package per module; controller → service → repository. No business logic in controllers.
- Never return entities; use request/response DTOs (Java records preferred).
- Validation with `@Valid` + Jakarta annotations on request DTOs.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) → standard error JSON.
- Custom exceptions: `NotFoundException` (404), `ForbiddenException` (403), `InvalidTransitionException` (409), `BadRequestException` (400).
- `BaseEntity` with id, createdAt, updatedAt (`@MappedSuperclass`, auditing).
- `spring.jpa.hibernate.ddl-auto=validate`; schema only via Flyway. Never edit an applied migration.
- Ownership/permission checks in services.
- Money: `BigDecimal`. Dates: `LocalDate` / `OffsetDateTime`.
- Tests for every service with business rules.

### Frontend (Next.js)

- TypeScript strict. API calls only through `src/lib/api.ts` (adds JWT, handles 401 → refresh/login).
- Server state with TanStack Query; forms with React Hook Form + Zod.
- Types for API responses in `src/types/`.
- Components: `components/ui` (shadcn) and `components/<feature>/`.

### AI service (Python)

- Routers thin; logic in `services/`; Pydantic schemas for every input/output.
- Config from env (`GEMINI_API_KEY`, `INTERNAL_API_KEY`, `LLM_MODEL`).
- pytest tests using `tests/data/quotations` samples.

### Git

- Branch per feature: `feature/<module>`; small commits; merge to `main` when tests pass.
- Commit message style: `feat(vendors): add availability calendar`, `fix(bookings): release expired holds`.
- Never commit `.env`, `.env.local`, `.venv`, `node_modules`, `target`.

---

## 18. Testing strategy

| Type | Tool | Focus |
|---|---|---|
| Backend unit | JUnit 5, Mockito | status transitions, refund calc, budget totals, permission checks |
| Backend integration | Spring Boot Test + Testcontainers (PostgreSQL) | booking hold/double booking, role access, migrations |
| API | Postman collection (+ Newman in CI) | each endpoint: success + one error case |
| AI | pytest | extraction accuracy vs expected JSON, invalid LLM output handling |
| Frontend E2E | Playwright | create event → request quotes → accept → book → record payment |
| Security | OWASP ZAP baseline + manual | cross-user data access, missing auth, file upload checks |

Definition of done for any feature: migration + API + UI + tests + Swagger visible + works in Docker Compose.

---

## 19. Deployment and environments

### Local (current)

- `docker compose up -d` → PostgreSQL 16 (`eventdb` / user `event` / password `event123`, host port 5433) and Redis 7 (6379).
- Backend: `cd backend && ./mvnw spring-boot:run` → http://localhost:8080 (Swagger: `/swagger-ui.html`).
- AI: `cd ai-service && .venv\Scripts\activate && uvicorn app.main:app --reload --port 8000` → `/docs`.
- Frontend: `cd frontend && npm run dev` → http://localhost:3000.

### Environment variables

| App | Variable |
|---|---|
| backend | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_ACCESS_MINUTES=15`, `JWT_REFRESH_DAYS=7`, `AI_SERVICE_URL`, `AI_INTERNAL_KEY`, `UPLOAD_DIR`, `CORS_ORIGINS`, `GOOGLE_CLIENT_ID`; dev profile only: `ADMIN_EMAIL`, `ADMIN_PASSWORD` |
| ai-service | `GEMINI_API_KEY`, `LLM_MODEL`, `INTERNAL_API_KEY` |
| frontend | `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_AI_URL` (dev only), `NEXT_PUBLIC_GOOGLE_CLIENT_ID` |

### Staging (from Phase 4)

- Frontend → Vercel. Backend + AI + PostgreSQL → Railway or Render.
- GitHub Actions: build + test all three apps on push to `main`.
- Seed data: 1 admin, 3 planners, 20 vendors (mixed categories/districts), 3 sample events.

---

## 20. Implementation phases

Sprints are 2 weeks, starting Monday 14 Dec 2026. Adjust dates to faculty milestones (interim, code review, final) once confirmed.

### Phase 0 – Setup (Sprint 1: 14–27 Dec) — status: mostly done

- [x] Repo structure, `.gitignore`, GitHub private repo
- [x] Docker Compose: PostgreSQL + Redis
- [x] Spring Boot backend skeleton, Flyway `V1__init.sql` (users, user_roles), Swagger, health endpoint, basic SecurityConfig
- [ ] Next.js frontend skeleton (Tailwind, shadcn, TanStack Query), system check page
- [ ] FastAPI AI service skeleton with `/health`
- [ ] CORS between frontend and backend
- [ ] GitHub Actions CI (build all three)
- [ ] Figma wireframes for 8 key screens
- [ ] Start interviews; collect sample quotations

**Acceptance:** all three apps run locally; home page shows Backend UP and AI UP; CI green.

### Phase 1 – Authentication & roles (Sprint 2: 28 Dec – 10 Jan)

- [ ] `common`: BaseEntity, GlobalExceptionHandler, error format, custom exceptions
- [ ] `users`: User entity, Role enum, UserRepository
- [ ] `auth`: register (BCrypt), login (access + refresh JWT), refresh, `/me`, JWT filter, role-based route protection
- [ ] Frontend: register (choose role), login, auth context/storage, protected routes, role-based dashboard redirect
- [ ] Seed admin user (dev profile)
- [ ] Tests: auth service, JWT filter, protected endpoint returns 401/403
- [ ] Docs: ERD for all tables, requirements from interviews

**Acceptance:** users of all four roles can register/log in and land on their own dashboard; protected API calls fail without token.

### Phase 2 – Event engine & vendor marketplace (Sprints 3–4: 11 Jan – 7 Feb)

- [ ] V2–V4 migrations: event_templates, events, tasks, budget_items, schedule_items, vendor tables
- [ ] Seed WEDDING template
- [ ] Create event from template (tasks + budget lines generated); list/get/update events
- [ ] Event workspace page with tabs from template modules
- [ ] Tasks, budget (planned/actual), schedule CRUD + UI
- [ ] Vendor profile, packages, availability calendar (vendor UI)
- [ ] Vendor search with filters (category, district, date available, max price); public vendor profile page
- [ ] Admin verification queue for vendors
- [ ] Tests: template → event generation, vendor search filters

**Acceptance:** customer creates a wedding and sees modules + starter tasks + budget; customer finds a verified photographer available on the event date.

### Phase 3 – Planners & quotations (Sprints 5–6: 8 Feb – 7 Mar)

- [ ] V5–V6 migrations: planner_profiles, planner_requests, quotation_requests, request_messages, quotations
- [ ] Planner profile + search; planner requests → proposals → accept (assign planner, decline others); management mode switch
- [ ] Ownership/permission service for events (owner vs assigned planner vs vendor)
- [ ] Quotation requests to multiple vendors; vendor inbox
- [ ] More-information Q&A loop (MORE_INFO_REQUIRED)
- [ ] Vendor submits quotation (form + file upload via documents module); versions
- [ ] Comparison view (same structure for all quotes); accept/reject
- [ ] Tests: transitions, permissions, versioning

**Acceptance:** customer hires a planner who can only see that event; three vendors quote (one after a more-info question); customer compares and accepts one.

### Phase 4 – Bookings, payments, dashboard (Sprints 7–8: 8 Mar – 4 Apr) — SAFE POINT

- [ ] V7–V8 migrations: bookings, payments, documents, notifications, audit_log
- [ ] Booking from accepted quotation with HELD state + hold expiry job; confirm → BOOKED availability
- [ ] Payment schedule lines, mark paid, receipt upload, balances per booking and event
- [ ] Budget actuals updated from payments
- [ ] Event dashboard: progress %, upcoming tasks, alerts (overdue tasks/payments), bookings summary
- [ ] In-app notifications + email for key events (new request, quote received, booking confirmed, payment due)
- [ ] Audit log writes for approvals/bookings/payments
- [ ] Deploy to staging; seed demo data
- [ ] Tests: double-booking prevention (integration), balance calculations

**Acceptance:** full flow works end to end **without AI** on staging; interim demo ready.

### Phase 5 – AI features (Sprints 9–10: 5 Apr – 2 May)

- [ ] AI service: OCR + PDF text, LLM client, `/extract-quotation` with schema validation + retry
- [ ] Backend `ai` module: proxy with internal key, store `ai_suggestions`, timeouts + fallback
- [ ] Vendor UI: upload quote → AI fills form → vendor/customer reviews and saves
- [ ] `/recommend-vendors` weighted scoring + reasons; show on vendor search page
- [ ] `/plan-event` budget split + checklist + timeline; apply-to-event after user confirms
- [ ] pytest with sample quotations; measure accuracy
- [ ] Tests: backend handles AI down/invalid output

**Acceptance:** uploaded quotation fills the comparison table and is editable; shortlist of 5 vendors with reasons; AI plan can be applied after user confirmation.

### Phase 6 – Cancellation, reviews, second category (Sprints 11–12: 3 May – 30 May)

- [ ] V9–V10 migrations: cancellations, cancellation_lines, reviews
- [ ] Cancellation workflow + refund calculation + audit history UI
- [ ] `/missing-info` AI suggestions in request flow
- [ ] Reviews (planner 5 criteria, vendors), responses, reports, rating aggregates
- [ ] DJ_PARTY template (registration/simple ticket module) using the same engine
- [ ] WhatsApp notifications (if feasible)
- [ ] Tests: refund calc, review eligibility

**Acceptance:** cancelled event shows correct refunds and full history; DJ party event works without new core code.

### Phase 7 – Testing, deployment, evaluation (Sprints 13–14: 31 May – 27 Jun)

- [ ] Fill test gaps; Playwright E2E for main flow; Newman in CI
- [ ] OWASP ZAP scan + fixes; file upload validation
- [ ] Performance smoke test (search, dashboard)
- [ ] User evaluation: 5–8 users, tasks, timings, SUS, AI accuracy, interviews
- [ ] Results in `docs/evaluation/`

**Acceptance:** CI green; staging stable; evaluation data collected.

### Phase 8 – Improve, document, submit (Sprints 15–16: 28 Jun – 25 Jul)

- [ ] Fix issues from evaluation; list rest as future work
- [ ] User guide, API docs (Swagger export + Postman), deployment guide
- [ ] Final report, demo video, presentation; code freeze

---

## 21. Current progress (as of 13 Dec 2026)

Done:
- Phase 0 code: three apps run locally, CORS, environment variables with `.env.example` files, CI workflow (not yet run on GitHub).
- Phase 1: register / login / refresh / `/me` with JWT, role protection, standard error format, dev admin seeder, frontend auth pages and per-role dashboards, backend integration tests.
- Google sign-in for login and register (needs a Google OAuth client id to work).

Open:
- First CI run; Figma wireframes; interviews and sample quotations; ERD (`docs/erd.png`); requirements summary.

Next: Phase 2 (event engine and vendor marketplace), see `docs/PLAN.md`.

---

## 22. Evaluation plan

| Measure | Method |
|---|---|
| Task completion | Users complete set tasks (create event, request quotes, compare, book, record payment); success rate and time |
| Coordination time | Time to collect and compare 3 quotations: current WhatsApp method vs platform |
| AI extraction accuracy | Field-level accuracy on 15–20 real/sample quotations |
| Recommendation quality | Planners rate relevance of top-5 shortlist |
| Usability | System Usability Scale (SUS) |
| Qualitative feedback | Short interviews after tasks |

---

## 23. Risks, assumptions and open questions

| Risk | Mitigation |
|---|---|
| Learning Spring Boot while building | Same module pattern everywhere; start with auth; ask mentor early |
| Scope too big | Only Must-have until Phase 4; extras become future work |
| Few real quotations for AI tests | Collect during interviews; create realistic samples if needed and state it |
| LLM cost/limits | Free tier, caching, manual fallback |
| No payment gateway for students | Payment tracking + receipts covers the requirement |
| Hard to find evaluation users | Recruit from interview participants early |
| Clash with other coursework | Buffer in Sprints 8 and 15 |

Open questions to confirm:
- Faculty milestone dates (interim, code review, final).
- Final product name (Eventora is a placeholder).
- Typical planner fee model (fixed vs % of budget), deposit norms, cancellation charges in Sri Lanka (from interviews).
- Which local payment gateway (if any) allows sandbox use.

---

## 24. Glossary

| Term | Meaning |
|---|---|
| Customer | Event owner who creates the event and approves decisions |
| Planner / Event handler | Professional who coordinates the whole event |
| Vendor | Provider of one service (venue, catering, photography, etc.) |
| Template | DB definition of an event category: modules, tasks, budget categories |
| Universal Event Engine | Mechanism that builds each event's workspace from its template |
| Quotation request | Request from customer/planner asking a vendor for a price |
| More Information Required | Status when a vendor needs more details before quoting |
| Hold | Temporary reservation of a vendor's date before confirmation |
| Human-in-the-loop | AI suggests; a person confirms every important action |
