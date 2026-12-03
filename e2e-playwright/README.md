# Browser tests (Playwright)
Run against the real stack. Not executed by the author.

    docker compose up --build            # in the repository root, in another terminal
    cd e2e-playwright
    npm install && npx playwright install chromium
    export DEMO_STAFF_PASSWORD=...       # the value from ../.env
    npm test
`student.spec.ts` uses DEMO0004 once; to re-run it, restart the stack with a fresh database (`docker compose down -v`) because a student can have only one active application per period.
