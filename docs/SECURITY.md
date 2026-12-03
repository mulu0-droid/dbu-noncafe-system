# Security design (what is implemented, what is not)

Implemented in code (verified only by reading and static checks; see STATUS_REPORT.md):
- **Authentication.** Students: university ID + one-time code emailed to the Registrar's email. Staff: BCrypt password + emailed code. Server-side sessions in PostgreSQL
  (cookie HttpOnly, Secure, SameSite=Lax, session id replaced at login), 30-minute idle timeout, CSRF token on every state-changing request.
- **No student enumeration.** `/auth/start` answers identically in content and timing for every ID (work happens in the background); expired/used/locked codes look like
  "invalid" by default; a per-ID attempt limit applies to unknown IDs too.
- **OTP.** SecureRandom, 5 min expiry, single use, stored only as HMAC-SHA256 with a server secret, 5 attempts then locked (row-locked), resend cooldown, hourly cap,
  one active code per student enforced by the database.
- **Authorisation.** Deny by default. Route rules in `SecurityConfig` AND role checks inside every service method, so a missing UI button or a forged request changes nothing.
  The matrix is in `docs/ROLES_AND_PERMISSIONS.md` and tested by `RbacMatrixIntegrationTest` (not yet run).
- **Separation of duties.** Only CAFE_MANAGER approves/rejects; an employee needs an explicit, time-limited (max 30 days), revocable, audited delegation. ICT_ADMIN has no access to
  applications or documents. Finance sees approved applications only, and only if enabled.
- **Data protection.** Phone, bank account and uploaded documents are AES-256-GCM encrypted (key from `DATA_ENCRYPTION_KEY`, record id bound as AAD). Bank numbers are masked
  everywhere except for Finance. Official student data is kept only as a submission-time snapshot.
- **Uploads.** Content-based validation (PDF/JPEG/PNG signatures), size and count limits, PDF active-content rejection, image size limit, random server-side names,
  files stored outside any web folder, downloads forced as attachments with `nosniff` and audited.
- **Audit.** Append-only `audit_logs` and `registration_history` (database triggers refuse UPDATE/DELETE). No OTPs, passwords or full emails are logged.
- **Staff passwords.** BCrypt(12), 5 wrong attempts lock the account for 15 minutes, temporary passwords force a change before anything else (enforced by a filter).
- **Transport/infra.** Nginx terminates HTTPS, HSTS, CSP, no-sniff, frame denial; Redis-backed rate limiting with local fallback; secrets only from environment; the backend refuses to start in `prod` with demo settings.

NOT implemented / known gaps:
- No antivirus scan of uploads (add ClamAV or the university scanner before storage).
- Audit tamper-evidence is a database trigger only. Use a database role without UPDATE/DELETE and ship logs off the server for stronger guarantees.
- No automatic bank-account verification (no API); bank verification starts as FINANCE_REVIEW and is set by Finance.
- Encryption key rotation is not built. Losing `DATA_ENCRYPTION_KEY` loses the encrypted data.
- Sessions: no absolute lifetime, no concurrent-session control, student and staff share one cookie name (one login at a time per browser).
- PDF reports use a Latin font: Ethiopic (Amharic) letters in a name will not render in the PDF.
- The Google Fonts dependency in `index.html` is allowed by the CSP until fonts are self-hosted.
- Student email notifications are not built (in-app notifications only).
- No load/performance testing was done; no performance figure is claimed.
- No penetration test or independent security review has been done. Get one before launch.
