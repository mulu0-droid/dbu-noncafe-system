# DBU Non-Cafe Student Registration – Student Portal (frontend)

React + TypeScript + Vite + Tailwind. Student portal only; the cafe portal was removed from this build (not rebuilt yet).
Languages: English and Amharic (አማርኛ), switchable from every header; the choice persists in `localStorage` (`dbu:lang`).

    npm install
    cp .env.example .env
    npm run dev

Mock mode is the default (`VITE_USE_MOCK=true`, fictional data, never included in production builds: `npm run check:bundle`). Demo code `123456` with: `DBU1400001` eligible · `…02` not eligible · `…03` period closed · `…04` already applied · `…05` eligibility unavailable · `…06` no official email.
Real mode: set `VITE_USE_MOCK=false` and `VITE_API_BASE_URL`. All calls live in `src/api/services.ts`; mock data only in `src/api/mock.ts`.

## Endpoint assumptions
Agreed endpoints used: `/auth/start`, `/auth/verify-otp`, `/auth/resend-otp`, `/auth/logout`, `/students/me`, `/registrations/eligibility`, `/registrations` (POST).
NOT in the agreed list, needs confirmation: `GET /terms/current` (`{version, title?, sections:[{heading?, paragraphs[]}]}`).
`POST /registrations` is multipart: `network` (`ETHIO_TELECOM` or `SAFARICOM`), `phone`, `bankAccountNumber`, `termsVersion`, `documents[]`. It returns `{reference, bankVerification}` where `bankVerification` is `VERIFIED`, `FINANCE_REVIEW`, or `NAME_MISMATCH`.

## Built
Landing, identify, OTP, dashboard, eligibility states, application form (read-only official info, phone, CBE account, uploads), review step, Terms and Conditions dialog and acceptance, separate Submit Application, success screen.
Eligibility page (`/eligibility`) added. Not built: Cafe Portal, application tracking (My application), notifications, help, profile, dark mode, admin terms publishing. The nav shows honest "not built yet" pages for My application and Notifications.

See `SECURITY.md` for the frontend/backend responsibility table.

## Phone and CBE account validation (backend must enforce)
Frontend rules live in `src/validation.ts`; `server-reference/validation.js` is a framework-neutral backend version. Backend must reject with HTTP 422 and codes `NETWORK_INVALID`, `PHONE_INVALID`, `BANK_INVALID`.
- CBE account: `^1000\d{9}$` (13 digits, starts with 1000, no spaces/letters/symbols).
- Ethio telecom: `^09\d{8}$`. Safaricom Ethiopia: `^07\d{8}$`. The prefix must match the selected `network`.
- Store `phone` and `bankAccountNumber` as strings (never integers). Do not trim, strip, or reformat before validating.
- These are format checks only. They do not prove the account exists or belongs to the student; Finance verifies ownership separately.

## Localization
All text lives in `src/i18n/en.ts` (source of truth) and `src/i18n/am.ts` (must define every key: the compiler enforces it; tests also check placeholders). Validation and API errors are i18n keys translated at render time. IDs, account numbers and phone numbers are never translated. Amharic uses self-hosted Noto Sans Ethiopic (`@fontsource`).
**The Amharic text is a draft and the sample Terms are placeholders.** DBU must approve the Terms and a native reviewer must check the translation. `GET /terms/current` may include optional `translations: { en: {title, sections}, am: {...} }` next to `version`; if a language is missing the dialog says so and shows English. (Needs backend confirmation.)

## Authentication flow
`/auth/start` -> `/auth/verify-otp` -> **`GET /students/me` (server confirms the session cookie)** -> `/eligibility`. If verify succeeds but `/students/me` fails, the student sees a clear error instead of a fake success. Signed-in students are redirected away from `/identify` and `/verify`. A session that expires mid-use returns the student to `/identify` with an explanation.

## Commands
    npm run dev          # http://localhost:5173
    npm run verify       # typecheck + tests + production-bundle check
    npm run build && npm run preview

## What the tests are (and aren't)
`tests/` run the real React tree in jsdom against `api/mock.ts` (MOCK) and a stub axios adapter (`contract.test.tsx`, real mode). They do not talk to Spring Boot, the Registrar, CORS, cookies or CSRF on a real server. `e2e/browser-e2e.mjs` is an optional real-Chromium check, also in mock mode.
