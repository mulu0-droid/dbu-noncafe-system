# OTP repair report (request, delivery, verification, resend)

## Honest scope
I cannot see your running system, your `.env`, your logs or your database; I worked from my copy of the source. So:
- **Problems A and C: root causes found in the code** (several, listed below). Fixed in code. NOT yet run.
- **Problem B (verify does not log the student in): I could NOT prove the cause from the code.** The code paths for the JSON names, the code hashing, expiry, attempt counting, session creation and CSRF all look correct on reading. Your audit table is the key clue: **no `OTP_VERIFY` row ever appeared, so the browser's verify request never reached the verification code.** I added a one-line-per-request diagnostic (no secrets) that will say exactly where it stops; section 4 is a decision table. I will not guess a fix for B blindly, and I did not weaken CSRF or sessions.
- Nothing below has been compiled or executed by me.

## 1. Root causes
### Problem A: email "sometimes" does not arrive
| # | Cause (all in my code) | Confidence |
|---|---|---|
| A1 | **Silent throttling.** A per-ID cooldown (60 s) and an hourly cap (5 codes per ID per hour, counting Start + Resend) drop the request without any email, by design (so IDs cannot be probed). Repeated testing with one demo ID reaches 5 quickly, and the screen looks identical. Audit shows `THROTTLED`. | High |
| A2 | **Two overlapping requests for one ID** (double click, retry) could each pass the cooldown check before either created a code; the second code then invalidated the first, so the student could type the code from the OLDER email and be told it is invalid. | Medium |
| A3 | **Several emails in the Mailpit inbox**, only the newest works, and nothing in the email said so. | High (usability) |
| A4 | Background failures were audited as a generic `NO_MATCH`, so "no record", "no email" and "email domain not allowed" were indistinguishable. | n/a (diagnosability) |
Checked and found fine: the background executor itself (bounded pool, tasks do run), 202 is not treated as delivery proof by the code, `otpExecutor` failures are caught and audited, SMTP wiring (your own test proved delivery works).

### Problem C: Resend does not send
| # | Cause | Confidence |
|---|---|---|
| C1 | **Countdown boundary race.** The on-screen 60 s starts when the answer arrives; the server measures 60 s from when the code was actually created, a moment later (background work). A Resend pressed right at 0:00 was refused silently. | High |
| C2 | The hourly cap (A1) applies to resends too. | High |
Resend itself does call `/api/v1/auth/resend-otp` with the retained ID and the CSRF header (checked in `Otp.tsx` and the API client).

### Problem B: verification
Reading found only one real input bug: the code box had `maxLength=6` and then stripped non-digits, so pasting `123 456` kept only `12345` (5 digits) and Verify stayed disabled. Fixed. The main cause of "no `OTP_VERIFY` audit rows" is still unknown (CSRF 403, per-IP 429, validation 4xx, or the session cookie are the candidates; see section 4).

## 2. What changed (files)
Backend: `config/AppProperties.java` (new `resendGrace`), `otp/OtpService.java` (cooldown minus grace), `auth/AuthService.java` (one request per ID at a time; explicit audit outcome and detail for every case; one safe log line per request; never the code or the email), `integration/email/SmtpOtpEmailSender.java` (email states request time and that only the newest code works), `security/AuthDiagnosticsFilter.java` (NEW), `security/SecurityConfig.java` (diagnostics filter; logs WHY a request was denied, e.g. `MissingCsrfTokenException`), `security/RateLimitFilter.java` (logs rate-limit hits), `resources/application.yml` (three optional env-driven tunables).
Frontend: `pages/student/Otp.tsx` (paste fix, waiting guidance), `pages/student/Identify.tsx` (ignores a second submit while one is pending), `i18n/en.ts` + `am.ts` (intro no longer claims the email was already sent; new help text; Amharic is a draft).
Tests added: `OtpServiceTest` (resend at the countdown boundary), `AuthServiceTest` (overlapping requests issue one code; audit reasons), `AuthDiagnosticsFilterTest` (proves no token/session value is logged), `frontend/tests/otp-input.test.tsx`.
Not changed on purpose: Docker Compose architecture, Mailpit, Mock Registrar, ports, HTTPS/mkcert, migrations (no SQL migration is needed), CSRF, session settings, the silent-throttle design.

## 3. Configuration
No change is required. Three OPTIONAL variables (defaults = today's behaviour; read from the backend container's environment):
| Variable | Purpose | Default |
|---|---|---|
| `OTP_MAX_PER_HOUR` | codes per ID per hour (Start + Resend) | 5 |
| `OTP_RESEND_COOLDOWN` | minimum wait between codes | 60s |
| `OTP_RESEND_GRACE` | tolerance at the end of the countdown | 5s |
To use them, add them to `.env` AND under `backend: environment:` in `docker-compose.yml` (lines are in this repo's compose); then recreate the backend. Optional Nginx change: add `limit_req_status 429;` under the `limit_req_zone` line so Nginx rate-limit answers are 429 (the frontend understands 429) instead of 503.

## 4. Finding the cause of Problem B (after applying the patch)
1. Rebuild (below). In the browser, request a code, type it, press Verify.
2. `docker compose logs backend --since 5m | Select-String "AUTH-REQ|OTP |Access denied|Rate limit"`
3. Browser DevTools, Network tab, click the `verify-otp` row: note the **Status** and the `code` in the response (no secrets).
| What you see | Meaning | Next step |
|---|---|---|
| `verify-otp -> 403 xsrfCookie=false` | the XSRF cookie is not reaching the browser/backend | check cookie in DevTools Application tab; proxy/cookie flags |
| `403 xsrfCookie=true xsrfHeader=false` | frontend not sending the header | frontend/axios config |
| `403 ... tokensMatch=false` | two different XSRF cookies (path/domain/old cookie) | clear site cookies, re-test; inspect cookie paths |
| `429` | rate limit (per IP or per ID) | wait, or raise the limit for tests |
| `400`/`422` | payload shape/validation | send me the response `code` |
| `400` with `code: OTP_INVALID` and audit row `OTP_VERIFY INCORRECT/EXPIRED/ALREADY_USED/...` | request reached the code check: wrong/old/expired code | use the NEWEST email; see audit outcome |
| `200` on verify, then `GET /students/me -> 401 sessionCookie=false` | the session cookie is not stored or not sent back | cookie flags (Secure/SameSite), proxy |
| `GET /students/me -> 503` | Registrar unreachable at that moment | check mock-registrar |
| no `AUTH-REQ` line at all | the request never reached the backend | Nginx/network |
Send me that one log line and the status code and I will fix B precisely.

## 5. Commands (PowerShell, project folder). None of these touch volumes or data.
    # 1. apply the patch (source files only; it does NOT contain .env, certificates, compose or nginx files)
    Expand-Archive -Path "$HOME\Downloads\otp-fix-patch.zip" -DestinationPath . -Force
    # 2. rebuild ONLY what changed (the frontend is built inside the nginx image)
    docker compose up -d --build backend nginx
    # 3. watch it start
    docker compose logs -f backend      # Ctrl+C when you see "Started"
    # diagnostics
    docker compose logs backend --since 10m | Select-String "AUTH-REQ|OTP |Access denied|Rate limit"
    docker compose exec app-db sh -c 'psql -U "$POSTGRES_USER" -d noncafe -c "SELECT occurred_at, action, outcome, detail FROM audit_logs ORDER BY id DESC LIMIT 15;"'
    docker compose exec app-db sh -c 'psql -U "$POSTGRES_USER" -d noncafe -c "SELECT status, attempts, created_at, expires_at FROM otp_challenges WHERE student_id = ''DEMO0001'' ORDER BY created_at DESC LIMIT 5;"'
    # OPTIONAL, development only: clear the cooldown/hourly count of ONE demo ID so you can keep testing (audit log is not touched)
    docker compose exec app-db sh -c 'psql -U "$POSTGRES_USER" -d noncafe -c "DELETE FROM otp_challenges WHERE student_id = ''DEMO0001'';"'
Optional unit tests (not run by me): `cd backend; mvn -Dtest=OtpServiceTest,AuthServiceTest,AuthDiagnosticsFilterTest test` and `cd frontend; npx vitest run tests/otp-input.test.tsx`.

## 6. Manual test procedure (your 16 cases)
| Case | How | Expect |
|---|---|---|
| Valid request | ID `DEMO0001`, wait up to a minute | email in Mailpit; audit `OTP_START SENT` |
| Correct code | use the NEWEST email | lands on eligibility |
| Wrong code | type 000000 | "not valid"; audit `OTP_VERIFY INCORRECT`; attempts +1 |
| Expired code | wait 5 minutes, then enter it | rejected (shows as invalid unless `OTP_DETAILED_ERRORS=true`) |
| Reused code | sign out, enter the same code again | rejected |
| Resend | wait for the timer (0:00 is now accepted), press Resend | new email; audit `OTP_RESEND SENT` |
| Old code after resend | enter the first email's code | rejected |
| Attempt limit | 5 wrong codes | further tries rejected, even the right one; request a new code |
| Request limit | more than 20 sign-in POSTs/min from one IP, or more than 5 codes/ID/hour | 429, or silently no email for the hourly case (audit `THROTTLED`) |
| Dismissed (`DEMO0002`) | sign in | eligibility says not eligible (identity and eligibility are separate) |
| Period closed | manager closes the period in Staff > Settings, then any student checks eligibility | "registration closed". NOTE: the period is global in this build, not tied to `DEMO0003` |
| No email (`DEMO0006`) | enter the ID | same screen, NO email, audit `NO_MATCH (no email on record)` |
| Registrar outage | `PUT http://localhost:8081/demo/outage {"enabled":true}` (needs the API key header), then start | same screen, no email, audit `REGISTRAR_UNAVAILABLE`; switch it off afterwards. NOTE: the outage is a switch, not tied to `DEMO0005` |
| SMTP failure | `docker compose stop mailpit`, then start; afterwards `docker compose start mailpit` | audit `EMAIL_FAILED (smtp: ...)`, challenge becomes `SEND_FAILED`, no usable code |
| Browser refresh | after login press F5 | still signed in. On the code screen F5 returns to the ID screen BY DESIGN (the pending state is kept only in memory); the earlier code still works until it expires, and a quick re-request is throttled |
| HTTPS/Nginx | whole flow on https://localhost | cookies work; DevTools shows `DBU_SESSION` and `XSRF-TOKEN` |

## 7. Still unverified
Everything above (nothing was run); the actual cause of Problem B; the Amharic text; the optional Nginx change.
