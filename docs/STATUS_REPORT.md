# Status report

Date of this build: 30 Nov 2026. Author environment: no Maven, no Docker, no internet (so no `npm install`), no browser, no PostgreSQL.
**Consequence: nothing here has been compiled or run. No functionality is claimed as tested at runtime.**

## 1. What exists (written)
| Area | Contents |
|---|---|
| Mock Registrar | Spring Boot service, own PostgreSQL schema + 20 fictional students (Flyway), `POST /api/v1/students/lookup`, API key, 200/400/401/404/503, outage switch, refuses `prod` profile |
| Main Backend (117 main Java files, 8 migrations) | student login (emailed code), sessions, CSRF, profile, eligibility (configurable rules/periods), versioned Terms, application submit with idempotency + duplicate prevention + encrypted secure uploads, correction/resubmit, notifications, staff login (BCrypt + emailed code, lockout, forced password change), 4 staff roles enforced in routes AND services, delegated approval, review/approve/reject, Cafe sync outbox (idempotent, retry, backoff), Finance reports (Excel + PDF from one frozen row set), account management, audit log, Redis/in-memory rate limiting, demo seeder |
| Frontend | your student portal kept as is, plus My application, Notifications, correction flow (`/apply?correct=1`), real dashboard progress, long upload timeout, and a new English-only Staff Portal (`/staff`) |
| Infra | Docker Compose (2 PostgreSQL, Redis, Mailpit, Mock Registrar, backend, Nginx+frontend), Nginx HTTPS config, mkcert + secrets scripts |
| Tests written | backend 105 JUnit tests in 21 files (+ 2 Testcontainers integration classes: full lifecycle and a role x endpoint matrix); mock-registrar 6; frontend 14 Vitest cases (11 staff logic + 3 My application/Notifications); Playwright specs (student, staff, RBAC); Postman collection with 60 requests |
| Docs | README, ROLES_AND_PERMISSIONS, FRONTEND_INSPECTION, REGISTRAR_API_CONTRACT, ICT_REQUIREMENTS, SECURITY, this report |

## 2. What was actually executed here
| Check | Result |
|---|---|
| `javac` parse of all Java files (backend main+test, mock-registrar) | 0 syntax errors (**not a compile**: Spring/JPA/POI libraries were unavailable, so type errors against those APIs can still exist) |
| `tsc` over frontend `src` + `tests` | no errors other than "module not found / implicit any" noise caused by missing node_modules (**not a full type check**; JSX and React types were not available) |
| YAML (`application*.yml`, `docker-compose.yml`) and Postman JSON | valid |
| Demo seed SQL | loads into a SQLite stand-in with the same CHECK values; 20 unique IDs, one without email, all emails `.invalid` |
| Test encryption key | decodes to exactly 32 bytes |
Nothing else was run. In particular NOT run: Maven builds, Flyway migrations on PostgreSQL, any Java or Vitest or Playwright test, Docker builds, `nginx -t`, Postman, the OTP emails, browsers.

## 3. Where I expect problems first (check these first)
1. First `mvn verify`: compile errors (library API mismatches), Hibernate schema validation vs the migrations (types, column names), Spring context start-up (bean wiring, property binding).
2. `@WebMvcTest` slice in the Mock Registrar test, Mockito strict-stubbing complaints in unit tests.
3. Testcontainers integration tests (they only run with Docker): CSRF + session cookie handling in MockMvc, multipart requests, async OTP email timing.
4. Nginx: `proxy_params.inc` include path, CSP blocking something the app needs.
5. Frontend: `npm run build` (strict TypeScript), existing 63 Vitest tests after my edits to `Apply.tsx`, `Dashboard.tsx`, `services.ts`.
6. Playwright selectors were written from the English UI strings and may need small adjustments.

## 4. Incomplete or deliberately limited
- Real Cafeteria Access adapter: NOT built (no API confirmed). Mock adapter for the demo; production mode `disabled` queues jobs without sending.
- Automatic bank-account verification: not possible; applications start as FINANCE_REVIEW.
- Email notifications to students: not built (in-app only). No antivirus scan of uploads. No key rotation. No load test.
- Staff Portal is English only; the new student-page Amharic is a DRAFT that needs a native speaker.
- Google Fonts still loaded by `index.html` (allowed in CSP); self-host before production.
- PDF report cannot render Ethiopic letters. Correction after a period closes is allowed (unconfirmed rule).
- All eligibility values, field formats, Terms text, Finance columns are demo/unconfirmed (see ICT_REQUIREMENTS.md). Student, staff and demo data are fictional and separated by the `demo` profile.
- No independent security review or penetration test has been done.

## 5. How to verify, in order
1. `scripts/make-certs.sh`, `scripts/gen-env.sh`, `docker compose up --build` and fix any build error.
2. `cd mock-registrar && mvn verify`, then `cd backend && mvn verify` (with Docker running so the integration tests execute).
3. `cd frontend && npm ci && npm test && npm run build`.
4. Open https://localhost, run the student and staff journeys by hand (README), then the Postman collection, then the Playwright specs.
5. Send me the first failures from each step; I will fix them round by round (or have Claude Code do it on your machine).
