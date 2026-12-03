# DBU Non-Cafe Student Portal: inspection, fixes, Amharic localization, test report

**Scope reality check.** The uploaded zip contains **only the Student Portal frontend** (React/Vite). It has **no Spring Boot backend, no Registrar API/DB, and no Cafe Portal** (the README says the cafe portal "was removed from this build"). Everything below is therefore about the student frontend, tested against its built-in mock and a stub HTTP adapter. Nothing was tested against real Spring Boot, the Registrar, the cafeteria system, or Finance. Items that need those are marked **NOT TESTED**, never PASS.

## 1. Existing architecture
React 18 + TypeScript + Vite + Tailwind; react-router v6, TanStack Query, axios, react-hook-form + zod. Auth is cookie-based by design (no tokens in JS). `VITE_USE_MOCK` (default true) swaps the API layer for `api/mock.ts`.

## 2. Folder purposes (from the code, nothing moved or deleted)
| Folder/file | Responsibility |
|---|---|
| `src/api/` | `client.ts` axios instance (credentials, CSRF, 401 event) · `services.ts` the only place endpoints are called · `errors.ts` status/code → i18n key (backend text never shown) · `mock.ts` fictional data (dev only) · `useErrMsg.ts` (new) |
| `src/auth/` | `AuthContext` session state · `ProtectedRoute` UI gating · `pending.ts` in-memory ID/OTP-step data · `context.ts`, `useAuth.ts` |
| `src/i18n/` (new) | `en.ts` source of truth, `am.ts` Amharic, provider + `LanguageSwitcher` |
| `src/layouts/` | `StudentLayout` signed-in shell |
| `src/pages/`, `pages/student/` | Landing, Identify, Otp, Dashboard, Apply, **Eligibility (new)**, shared eligibility helpers, `Soon` (honest "not built" page) |
| `src/components/` | `ui.tsx` primitives, `FileInput`, `TermsDialog` |
| `src/validation.ts`, `server-reference/validation.js` | CBE/phone rules; framework-neutral backend copy |

## 3. Empty / unused / duplicated / incomplete
- **Empty folders:** none. **Duplicated components:** none found.
- **Unused:** `StatusBadge` + `AppStatus` (nothing renders application statuses yet); `server-reference/validation.js` is reference-only by design.
- **Incomplete:** `My application` and `Notifications` routes render a "not built yet" page (need endpoints not in the agreed list); Dashboard progress is a fixed "stages 1–2 done"; no Cafe Portal; no idle-timeout warning.

## 4. Root cause of the repeated ID/OTP problem
`Otp.onSuccess` ran `pending.clear()` and `setUser()` **before** the route change committed, while the page rendered `<Navigate to="/identify">` whenever the in-memory `pending` store was empty. Whether the student landed on eligibility or bounced to `/identify` depended on React/Router update scheduling. The session *had* been created, which is why "doing it again" worked.
**Evidence:** in jsdom the original code passed 6/6 with default scheduling but **failed 3/3** (`/verify → /identify` after the success toast) when router updates were wrapped in `startTransition` (the React Router v7 default that the console warning announces). I could not trigger it on the unmodified mock with default scheduling, so I cannot prove this was the exact trigger on your machine. Two additional defects can produce the same symptom against a real backend and were also fixed (below).

## 5. The fix
1. `Otp` snapshots `pending` once at mount, so clearing it can never change what renders; any signed-in student reaching `/verify` or `/identify` is redirected to `/eligibility`.
2. After `/auth/verify-otp` the client calls **`GET /students/me`** and only then marks the user signed in. If the server session isn't there, the student sees a clear error (not a fake "verified" toast followed by a 401 bounce later).
3. The initial session-restore `/students/me` can no longer overwrite a newer sign-in or sign out a user who just verified.
4. New `/eligibility` page (workflow step 10); Enter submits the OTP form; "Use a different ID" link; session expiry shows an explanatory notice.
Verified: 6/6 jsdom runs including `startTransition`, plus real Chromium on the production build: path trail `/identify → /verify → /eligibility`, refresh keeps session, back button never shows the ID form.

## 6. Localization
Typed dictionaries (`en.ts` → `am.ts` must define every key, enforced by the compiler; tests also check placeholder parity and that every Amharic string contains Ethiopic script). Language switcher in landing, identify, OTP, signed-in header and inside the Terms dialog; persisted in `localStorage`; sets `<html lang>` and page title. Validation and API errors are keys translated at render time (change language and visible errors re-translate). IDs, phone and account numbers are never translated. Self-hosted Noto Sans Ethiopic. Terms: complete sample EN + AM texts (9 sections each), switchable while reading, checkbox never preselected, acceptance is separate from submission. **Amharic is my draft and the Terms are labelled samples: both need DBU/native-speaker review.** Cafe Portal strings: **not done** (portal doesn't exist in this build).

## 7. Frontend bugs found and fixed
1. Login/navigation race (above). 2. UI trusted the verify response without confirming a session. 3. Stale initial `/students/me` could overwrite fresh auth. 4. **Mock data (fictional student, demo OTP) shipped inside production bundles** even with mock off; now lazy-loaded and excluded (`npm run check:bundle` enforces). 5. Phone/CBE errors didn't appear until a network was chosen (zod cross-field check skipped). 6. ID error text said "letters and numbers only" but `/` is allowed. 7. No way back from the OTP step to change the ID; Enter key didn't submit. 8. Everything hardcoded in English. 9. Toasts covered header controls on phones; app name truncated at 375 px. 10. No eligibility page despite the specified workflow.

## 8. Backend integration
**Cannot be compared: no backend was provided.** What was verified is what the frontend *sends* (stub adapter): methods/paths, `withCredentials`, base URL from env, body shapes, `Idempotency-Key`, no IDs in URLs, and that the submit form contains only `network, phone, bankAccountNumber, termsVersion, documents` (never name/ID/department). Risks to check on the real server: CORS `allowCredentials` with explicit origin; Spring Security 6 **deferred CSRF**, where the `XSRF-TOKEN` cookie may not exist before the first POST (`/auth/start`) unless a filter forces it; `verify-otp` must actually set the session cookie; `/students/me` must return the full student fields (`universityId`, `department`, `year`); `GET /terms/current` is not in the agreed list.

## 9. Security
Addressed: mock data out of prod bundle; session confirmed from server; no sensitive data in storage (only `dbu:lang`); backend error text never rendered; account number masked on review; no IDs in URLs (IDOR surface); duplicate-submit guards + idempotency key; cached eligibility invalidated after submit. **Still open:** backend must enforce authorization/eligibility/terms/validation independently (frontend gating is UX only); eligibility `reason` is still rendered as raw backend text (ask for a `reasonCode`); document viewing and Cafe role checks are untestable here.

## 10. Test results
Legend: **PASS (mock)** = executed against `api/mock.ts` in jsdom (63 automated tests, stable over 5 consecutive runs) and/or real Chromium; the mock simulates backend rules and proves frontend behavior only.

| # | Case | Expected | Actual | Result |
|---|---|---|---|---|
| 1 | Valid mock ID | masked email + OTP step | as expected | PASS (mock) |
| 2 | Invalid ID | identical screen, generic failure at code step | as expected | PASS (mock) |
| 3 | No official email | no address shown; code can't succeed | as expected (simulated; real Registrar behavior unknown) | PASS (mock) |
| 4 | Successful OTP | session + eligibility | as expected | PASS (mock); real server NOT TESTED |
| 5 | Incorrect OTP | error, field cleared, stay | as expected | PASS (mock) |
| 6 | Expired OTP | Verify disabled / `OTP_EXPIRED` mapped | as expected | PASS (mock) |
| 7 | Reused OTP | `OTP_USED` | as expected (service level) | PASS (mock) |
| 8 | Repeated OTP requests | resend cooldown; 429 lockout | as expected | PASS (mock) |
| 9 | Verify → eligibility directly | no return to ID page | **original code FAIL 3/3 under startTransition**; fixed code 6/6 + Chromium | PASS (fixed) |
| 10 | Refresh eligibility | session kept | as expected (jsdom + Chromium) | PASS (mock) |
| 11 | Logout | session ended, protected pages blocked | as expected | PASS (mock) |
| 12 | Ineligible student | blocked message | as expected | PASS (mock) |
| 13 | Registration closed | blocked message | as expected | PASS (mock) |
| 14 | Duplicate application | "already applied" after submit | as expected | PASS (mock) |
| 15 | Successful submission | reference + bank status | as expected | PASS (mock) |
| 16 | Missing fields | Review disabled / doc flagged | as expected | PASS |
| 17 | Invalid CBE | specific messages | as expected | PASS |
| 18 | Invalid phone | prefix/length messages | as expected | PASS |
| 19 | Terms not accepted | Submit disabled, box unchecked | as expected | PASS |
| 20 | View own application | n/a | page not built | **NOT TESTED** |
| 21 | Other student's application | backend denies | frontend sends no IDs (tested); backend authorization untested | **NOT TESTED** |
| 22–25, 27 | Cafe review, unauthorized Cafe access, Manager-only actions, finance report | n/a | **no Cafe Portal in this build** | **NOT TESTED** |
| 26 | Failed cafeteria integration | n/a | no integration present | **NOT TESTED** |
| 28 | EN/AM switching | whole flow translates | as expected | PASS |
| 29 | Refresh after language change | persists | as expected | PASS |
| 30 | Back/forward | no protected page leaks | as expected (jsdom + Chromium) | PASS |
| + | Amharic layout at 375/768/1280 px | no overflow/clipping | automated check passed on 6 screens × 3 widths; I also eyeballed 2 screenshots and fixed 2 issues | PASS |
| + | Real-mode request contract | endpoints/bodies as documented | as expected (stub adapter) | PASS (stub) |

## 11. Remaining incomplete
Cafe Portal (all of section 8's Cafe list, Cafe-side Amharic, role checks, Excel export, registration-period admin); My application; Notifications; real-backend integration testing; native Amharic review; scroll-to-end requirement for Terms (not required by brief); idle timeout.

## 12. Commands
```
cd dbu-noncafe && npm install && cp .env.example .env
npm run dev            # frontend http://localhost:5173 (mock mode by default)
npm run verify         # typecheck + 63 tests + production-bundle check
npm run build && npm run preview
```
Backend: not provided. For real mode set `VITE_USE_MOCK=false` and run your Spring Boot service on `http://localhost:8080` (default API base `http://localhost:8080/api/v1`).

## 13. Environment variables
`VITE_API_BASE_URL` (default `http://localhost:8080/api/v1`; production builds require HTTPS or a relative path), `VITE_USE_MOCK` (`true` default; `false` for the real backend). No secrets belong in the frontend.

## 14. Questions needing confirmation
1. Can you share the Spring Boot project (or OpenAPI spec) and a Registrar API sample? Without them real integration can't be verified. 2. Should I rebuild the Cafe Portal? If so: which endpoints exist (`/admin/*`?), role names (Employee vs Manager), and who does what. 3. Does `verify-otp` set the cookie, and what does `/students/me` return? 4. How will Terms be delivered in two languages (`translations` object, `Accept-Language`, or two endpoints)? 5. Should the backend return an eligibility `reasonCode`? 6. Is "ኖን-ካፌ" the term students use? 7. Final Terms, Amharic translation, phone/CBE formats, upload rules, and registration-period rules from DBU.
