# DBU Non-Cafe Registration System

Monorepo: `frontend/` (your React app, extended), `backend/` (Spring Boot Main Backend), `mock-registrar/` (fictional demo Registrar with its own
database), `nginx/`, `scripts/`, `postman/`, `e2e-playwright/`, `docs/`.

## STATUS: written and statically checked, NOT YET RUN
Everything below was written in an environment with no Maven, Docker, internet or browser, so **nothing has been compiled, started or tested
at runtime**. Read `docs/STATUS_REPORT.md` for the exact list of what was checked, what was not, and what is incomplete.
Do not treat this as production-ready until you have run it and the tests pass on your machine.

## Run the demo stack (needs Docker and mkcert)
    scripts/make-certs.sh        # once: local HTTPS certificate (mkcert)
    scripts/gen-env.sh           # once: creates .env with random secrets (never commit .env)
    docker compose up --build
- App: https://localhost         - Fake email inbox (Mailpit): http://localhost:8025
- Swagger (demo only): https://localhost/swagger-ui/index.html       - Mock Registrar (for Postman): http://localhost:8081

## Try it
**Student:** open https://localhost, enter `DEMO0001`, read the 6-digit code in Mailpit, apply.
**Staff:** open https://localhost/staff/login. Password = `DEMO_STAFF_PASSWORD` from `.env`; the one-time code arrives in Mailpit at `<username>@staff.demo.invalid`.
| Account | Role | What it can do |
|---|---|---|
| demo.employee, demo.employee2 | CAFE_EMPLOYEE | review, open documents, request corrections (cannot approve unless the manager delegates) |
| demo.manager | CAFE_MANAGER | everything above + approve/reject, retry Cafe update, reports, periods, rules, terms, delegations |
| demo.finance | FINANCE_EMPLOYEE | approved applications, bank verification, submitted reports (only if `FINANCE_ACCESS_ENABLED=true`) |
| demo.ict | ICT_ADMIN | staff accounts, read-only settings, audit log. NO applications, NO documents |
Demo students DEMO0001 to DEMO0020 and what each tests: `docs/REGISTRAR_API_CONTRACT.md`.

## Tests (run them yourself)
    cd mock-registrar && mvn verify          # unit/slice tests
    cd backend && mvn verify                 # unit tests + integration tests (the integration tests start PostgreSQL via Docker and are skipped without it)
    cd frontend && npm ci && npm test        # Vitest (mock-backed)
    cd e2e-playwright && npm install && npx playwright install chromium && npm test   # real browser against the running stack
    postman/noncafe.postman_collection.json  # import into Postman (see the collection description)

## Where things are documented
`docs/STATUS_REPORT.md` (done / checked / unchecked / open), `docs/ROLES_AND_PERMISSIONS.md`, `docs/FRONTEND_INSPECTION.md`,
`docs/REGISTRAR_API_CONTRACT.md`, `docs/ICT_REQUIREMENTS.md` (what must come from DBU ICT), `docs/SECURITY.md`.

## Production: what must be different
Profile `prod` (the backend refuses to start with demo settings), a real certificate, real SMTP, ICT's real Registrar API (change only
`REGISTRAR_BASE_URL` / `REGISTRAR_API_KEY`), `CAFE_MODE=disabled` until a real Cafe adapter exists, `OTP_DETAILED_ERRORS=false`,
no Swagger, a dedicated database account without UPDATE/DELETE on `audit_logs`, backups of PostgreSQL **and** the uploads volume **and** `DATA_ENCRYPTION_KEY`
(losing the key makes phone numbers, bank accounts and documents unreadable).
