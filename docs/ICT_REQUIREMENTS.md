# What DBU ICT / the business owners must confirm or provide

**Registrar API** (today: a demo Mock Registrar built from OUR proposal in `REGISTRAR_API_CONTRACT.md`)
- Does the API exist, who builds/hosts it, its URL, the real request/response contract, authentication method (we propose HTTPS + API key + IP allow-list), test environment, availability and contact.
- Real field values: academic status list (and the meaning of the "append-fail"-type categories), registration status, faculty/department naming, academic year.
- Real student ID format and whether it is case-sensitive (the frontend currently accepts letters, digits and "/", max 30).
- Whether every student has an official email, and its domain(s) (set `EMAIL_ALLOWED_DOMAINS`).
- Written approval to share these fields, and whether Bahir Dar University (developer of the portal) must agree.

**Email** SMTP host/port/TLS, sender address, credentials, sending limits.

**Cafeteria Access System** Is there an API? If yes: contract, authentication, idempotency support. If no: what is allowed (manual process). Until then `CAFE_MODE=disabled`: approvals queue
a sync job but nothing is sent, and the application shows "being set up".

**Finance** Do Finance staff get system access (`FINANCE_ACCESS_ENABLED`)? The exact Excel/PDF columns (`REPORT_COLUMNS`). Is automatic CBE account-name verification possible?

**Policy owners (provisionally the Cafe Manager)** Eligibility rules (allowed academic statuses, registration status, academic year range), registration periods, the official Terms text
(English and Amharic), whether corrections may be answered after a period closes, document requirements (types, sizes, count), field formats (phone, CBE account).

**Hosting** Server/VM, Java 21, PostgreSQL, Redis, reverse proxy and real TLS certificate, outbound firewall rules to the Registrar and SMTP, backup policy for PostgreSQL, the uploads volume and the encryption key,
log retention rules, data-protection/retention policy for student records and uploaded documents.

**Staff** Who gets which role; who may be a delegate for approval; how temporary passwords are handed over.
