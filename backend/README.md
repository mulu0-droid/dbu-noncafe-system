# Main Backend (Spring Boot 3 / Java 21)
See the root `README.md` and `docs/PHASE1_REPORT.md`. Configuration is by environment variables only (see root `.env.example`).
Run tests: `mvn verify` (needs Java 21 + Maven + internet once). **Not yet compiled or run by the author.**
Profiles: `dev` (Swagger on, local), `prod` (StartupGuard refuses demo settings). The Mock Registrar is a separate service in `../mock-registrar`.
