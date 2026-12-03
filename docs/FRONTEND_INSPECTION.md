# Frontend inspection (student portal)

Source: your uploaded `dbu-noncafe-updated.zip`, read file by file. The frontend copy in `frontend/` is **unmodified**.
Nothing here was executed: this environment has no internet, so `npm install` and the 63 existing Vitest tests could not be run by me.
The previous author's `REPORT.md` says they were run (in mock mode). I have not verified that.

## 1. What the zip contains / does not contain
Contains: React 18 + TypeScript + Vite + Tailwind student portal (English + Amharic), 63 Vitest tests, an optional puppeteer e2e script.
Does **not** contain: any backend, Mock Registrar, database, Docker files, Nginx config, or a Cafe/staff portal (`Role = 'STUDENT'` only; `README` says the cafe portal "was removed from this build").

## 2. Pages and routes (`src/App.tsx`)
| Route | Page | Auth | What it does | API calls |
|---|---|---|---|---|
| `/` | Landing | public | Intro, 6 workflow steps, "Start" link | none |
| `/identify` | Identify | public (redirects to `/eligibility` if signed in) | Form: `universityId` (zod: required, max 30, `^[A-Za-z0-9/]+$`) | `POST /auth/start` |
| `/verify` | Otp | public; needs in-memory `pending` (else back to `/identify`) | 6-digit code, expiry + resend countdowns, 429 lock countdown, "use different ID" | `POST /auth/verify-otp`, then `GET /students/me`; `POST /auth/resend-otp` |
| `/dashboard` | Dashboard | STUDENT | 6-stage progress (fixed at "2 done"), link to eligibility | none (comment says `GET /registrations/me` "not built") |
| `/eligibility` | Eligibility | STUDENT | Shows ELIGIBLE or a blocked card; retry button for UNAVAILABLE/PERIOD_CLOSED | `GET /registrations/eligibility` |
| `/apply` | Apply | STUDENT | Form step -> review step -> Terms dialog -> submit -> success screen | `GET /registrations/eligibility`, `GET /terms/current`, `POST /registrations` |
| `/my-application` | Soon | STUDENT | "not built yet" placeholder | none |
| `/notifications` | Soon | STUDENT | "not built yet" placeholder | none |
| `*` | redirect to `/` | | | |
Layout: `StudentLayout` (nav, language switcher, sign out -> `POST /auth/logout`).

## 3. Forms
1. **Identify**: `universityId`.
2. **OTP**: `code` (digits only, exactly 6; Verify disabled until expiry > 0 and not locked).
3. **Apply**: `network` (radio `ETHIO_TELECOM` | `SAFARICOM`), `phone` (`^09\d{8}$` / `^07\d{8}$` by network), `bankAccountNumber` (`^1000\d{9}$`), documents (PDF/JPG/PNG, <= 5 MB each, max 3, at least 1), then Terms acceptance (checkbox inside dialog, never pre-ticked) and a separate Submit.
   Official name/ID/department are shown read-only and are **never sent**; the backend must read them from the Registrar.
All validation messages are i18n keys; backend `message` text is never rendered.

## 4. API requests the frontend makes (real mode)
Base URL `VITE_API_BASE_URL` (default `http://localhost:8080/api/v1`). axios: `withCredentials: true`, timeout 20 s, XSRF cookie `XSRF-TOKEN` copied to header `X-XSRF-TOKEN`.
| Request | Body | Expected success response |
|---|---|---|
| `POST /auth/start` | `{universityId}` | `{maskedEmail?, expiresInSeconds, resendAfterSeconds}` |
| `POST /auth/resend-otp` | `{universityId}` | same shape |
| `POST /auth/verify-otp` | `{universityId, code}` | `Student` (see below); **must set the session cookie** |
| `GET /students/me` | | `Student` = `{id, name, role:'STUDENT', universityId, department, year?, maskedEmail?}`; 401 if no session |
| `POST /auth/logout` | | any 2xx (frontend ignores failures and clears locally) |
| `GET /registrations/eligibility` | | `{status: ELIGIBLE \| NOT_ELIGIBLE \| PERIOD_CLOSED \| UNAVAILABLE \| EXISTING_APPLICATION, reason?}` |
| `GET /terms/current` | | `{version, title?, sections:[{heading?, paragraphs[]}], translations?:{en:{title,sections}, am:{...}}}` (**not in the agreed endpoint list**) |
| `POST /registrations` | multipart: `network, phone, bankAccountNumber, termsVersion, documents[]`; header `Idempotency-Key: <uuid>` | `{reference, bankVerification: VERIFIED \| FINANCE_REVIEW \| NAME_MISMATCH}` |
Error handling (`src/api/errors.ts`): the frontend picks a message from `status` and optional JSON `code`. Codes it knows: `OTP_INVALID, OTP_EXPIRED, OTP_USED, DUPLICATE, PERIOD_CLOSED, TERMS_REQUIRED, TERMS_OUTDATED, NETWORK_INVALID, PHONE_INVALID, BANK_INVALID, FILE_REJECTED`, plus 429 (reads `Retry-After` header or `retryAfterSeconds`), 401, 403, 5xx, offline. Any 401 outside `/auth/*` and `/students/me` triggers a "session expired" wipe + redirect.
Validation failures must be **HTTP 422** with those codes (per README).

## 5. Authentication requirements the backend must satisfy
1. Session = HttpOnly cookie set by `verify-otp`; frontend stores no token.
2. **CSRF cookie must exist before the first POST.** The first POST is `/auth/start` and the frontend never calls a "get CSRF" endpoint. The only earlier request is the page-load `GET /students/me` (a 401 when signed out). So the backend must set `XSRF-TOKEN` on *every* response, including that 401.
3. Frontend treats a 200 from `verify-otp` as unproven and immediately calls `GET /students/me`.
4. `/auth/start` must answer identically (shape and timing) for known and unknown IDs.
5. Cookies work cleanly only if frontend and API share one origin: plan is Nginx serving both on `https://localhost` with `VITE_API_BASE_URL=/api/v1`.

## 6. Findings (gaps and risks, none fixed yet)
| # | Finding | Impact | Plan |
|---|---|---|---|
| F1 | Contract differs from my earlier backend: field names (`universityId`/`code`), response shapes, error codes (`OTP_INVALID/OTP_USED`), 422 for validation | Frontend would break | Align the **backend** to the frontend. No frontend change. |
| F2 | CSRF cookie not available before first POST | Every first login would fail with 403 | Backend CSRF-cookie filter (change in backend only) |
| F3 | `maskedEmail` in `/auth/start`: mock omits it for "no email" students and shows a constant mask otherwise | Omission would reveal which IDs lack email | Backend returns an identical constant-format mask for all IDs. **Decision needed** (section 8) |
| F4 | NOT_ELIGIBLE `reason` rendered as raw backend text, untranslated | Language mixing; risk of leaking internal text | Backend sends fixed non-sensitive reason text now; optional tiny frontend change later to use a `reasonCode` |
| F5 | Dashboard progress hard-coded at 2; `My application` and `Notifications` are placeholders | Student can't see status after submitting | Add `GET /registrations/me` and build **My application** page in the existing style (small frontend addition, needs your OK) |
| F6 | No staff portal exists (single role union, no staff routes, no staff i18n) | Required by your brief | New staff screens in the same style (needs your OK; see section 8) |
| F7 | Uploads: 3 files x 5 MB = 15 MB, axios timeout 20 s | Slow connections may time out | Keep rules (they are "placeholders until DBU confirms"); configure Nginx/Spring limits to match; note the timeout risk |
| F8 | `index.html` loads Google Fonts from the internet | Offline/campus network, CSP, privacy | Optional: self-host fonts (Amharic font is already self-hosted) |
| F9 | Frontend ID regex excludes `-`, `_`, `.` | Backend pattern must not be looser than needed | Backend uses `^[A-Za-z0-9/]{1,30}$`; real DBU ID format still unconfirmed |
| F10 | `e2e/browser-e2e.mjs` uses puppeteer in mock mode only; no Playwright | You asked for Playwright | Add Playwright tests against the real stack (Docker). Keep old script. |
| F11 | Demo hint text on Identify shows only in mock mode (`USE_MOCK`) | Fine | no change |
| F12 | Terms: acceptance must be recorded server-side with version, student, timestamp, reference | Legal evidence | Backend `terms_versions` + `terms_acceptances` tables |

## 7. Preservation commitments
Design, layout, styling, routes, i18n keys and tests stay as they are. Planned frontend changes are limited to: (a) setting `.env` to real mode with `VITE_API_BASE_URL=/api/v1`, (b) My application page, (c) staff portal as **new** files, (d) optional `reasonCode` mapping. Each will be shown as a diff.

## 8. Decisions needed from you
(Answered by the project owner; see STATUS_REPORT.md.)


## 9. Resolution of the findings (status after the build; none verified at runtime)
| # | Finding | What was done |
|---|---|---|
| F1 | Contract mismatch | Backend aligned to the frontend (names, shapes, error codes, 422); no frontend change needed |
| F2 | CSRF cookie before first POST | `CsrfCookieFilter` sets it on every response, including the page-load 401 |
| F3 | masked email in /auth/start | Decision: no masked email at all; constant answer, background processing |
| F4 | NOT_ELIGIBLE reason text | Backend sends fixed non-sensitive text + `reasonCode`; frontend unchanged |
| F5 | Dashboard / My application / Notifications | Implemented as new pages; Dashboard progress now follows the real status |
| F6 | No staff portal | New English-only portal under `src/staff/` |
| F7 | Upload timeout | Uploads use a separate 120 s timeout; Nginx/Spring limits aligned (16 MB) |
| F8 | Google Fonts | NOT fixed; allowed in the CSP until fonts are self-hosted |
| F9 | ID regex | Backend uses the same `^[A-Za-z0-9/]{1,30}$` |
| F10 | Playwright | Added in `e2e-playwright/` (not run) |
| F11 | Demo hint | Unchanged |
| F12 | Terms acceptance | Stored server-side with version and timestamp on every application |
Frontend files changed: `App.tsx`, `api/client.ts`, `api/services.ts`, `api/mock.ts`, `types.ts`, `i18n/en.ts`, `i18n/am.ts`, `pages/student/Apply.tsx` (correction mode), `pages/student/Dashboard.tsx`. New: `pages/student/MyApplication.tsx`, `Notifications.tsx`, `src/staff/*`, `tests/staff.test.ts`, `tests/myapp.test.tsx`.
