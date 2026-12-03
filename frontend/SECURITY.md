# Security notes

Frontend checks are usability aids. Every control below must also be enforced by Spring Boot. This document does not claim the frontend prevents any attack by itself.

| Threat | Frontend does | Backend MUST |
|---|---|---|
| ID enumeration | One identical screen for every well-formed ID; wording says "if registered"; wrong ID/code gives the same OTP error | Return the same `/auth/start` shape and timing for unknown IDs (decoy or omit `maskedEmail`); rate-limit per IP and per ID; monitor |
| OTP brute force | Disables Verify and shows a countdown on HTTP 429 (`Retry-After` or `retryAfterSeconds`); clears the code after each attempt | Cap attempts, lock out, throttle resend |
| OTP replay | Maps `OTP_EXPIRED`, `OTP_USED`, `OTP_INVALID` to clear messages; code lives only in component state | Single-use, short expiry, hashed storage |
| IDOR | Student calls use `/me` endpoints only; no IDs in URLs or params | Check ownership of every record, document, notification |
| XSS | React escaping only; no `dangerouslySetInnerHTML`; file names rendered as text | Sanitize stored input; send a CSP header (below) |
| CSRF | `withCredentials` plus `XSRF-TOKEN` cookie copied to `X-XSRF-TOKEN` | Validate the token; SameSite cookies |
| Session not established | After `/auth/verify-otp` the client calls `/students/me` and only then treats the user as signed in | Set the session cookie on verify-otp; return 401 on `/students/me` otherwise |
| Session hijack | No tokens in JS or storage; 401 triggers wipe, cache clear, redirect; build fails on non-HTTPS API URL | `Secure; HttpOnly; SameSite` cookies, HSTS, expiry |
| SQL injection | No queries client-side | Parameterized queries |
| Privilege escalation | Student-only routes (the cafe portal is not part of this build) | Role checks on every `/admin/*` call |
| File upload | Type, extension, size, and count checks; rules shown | Verify content type, scan, store privately, serve only through an authenticated, ownership-checked endpoint (never public URLs) |
| Duplicate requests | Disabled button, `sent` guard, confirm step, one `Idempotency-Key` per form | Honour the key; reject duplicate applications |
| Info exposure | Backend `message` is never rendered; messages come from `src/api/errors.ts`; email shown masked; production build drops `console.*`; no ID in URLs | Return no stack traces or SQL errors; log server-side |

## Recommended response headers (set at the web server or Spring)
`Content-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; connect-src 'self' <API origin>; frame-ancestors 'none'` plus `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`. Serving the app and API under one site avoids cross-site cookie problems.

## Known gaps
No idle-timeout warning yet. Notifications and document-viewing pages are not built; when they are, they must use only `/me`-scoped endpoints. Mock mode keeps a non-credential flag in sessionStorage; real mode stores nothing. The only persistent browser storage is the language preference (`dbu:lang`). Mock code and demo data are excluded from production bundles (`npm run check:bundle`). The eligibility `reason` text from the backend is still rendered as plain text (untranslated): ask the backend for a `reasonCode` instead.

## Official data, bank details, and terms
- Name, university ID, department, and year are shown read-only from `/students/me`. They are never sent in the submit request, so the browser cannot supply or alter them. The backend must re-fetch them from the Registrar itself.
- The CBE account number is the only bank field collected. It is shown masked (last 4 digits) on review. The frontend never decides verification: it shows the result the backend returns (`VERIFIED`, `FINANCE_REVIEW`, `NAME_MISMATCH`). If the bank check is unavailable the backend should return `FINANCE_REVIEW`.
- Terms text is fetched from the backend and rendered as plain text (no HTML). The frontend sends `termsVersion` with the submission. The backend must reject a missing or outdated version (`TERMS_REQUIRED` / `TERMS_OUTDATED`) and record student ID, version, server timestamp, and application reference. Client-side acceptance state is not evidence.
- Publishing new versions, keeping old ones for audit, and requiring re-acceptance are administrator/backend functions. No admin UI exists in this build.
