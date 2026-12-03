# Registrar API contract (PROPOSAL, not confirmed by DBU ICT)

The Main Backend talks to the Registrar only through this contract. The demo **Mock Registrar** implements it with fictional data.
When ICT provides a real API, either it matches this contract (change only `REGISTRAR_BASE_URL` and `REGISTRAR_API_KEY`) or only `HttpRegistrarClient` changes.

## Authentication
Header `X-Api-Key: <key>` on every call, over HTTPS (plain HTTP only inside a private demo network). Wrong/missing key -> `401 {"error":"unauthorized"}`.

## POST /api/v1/students/lookup
Request: `{"studentId":"DEMO0001"}` (letters, digits, `/`, max 30; upper-cased by the server). POST so the ID is not in URLs/logs.
| Status | Body | Meaning |
|---|---|---|
| 200 | `{studentId, fullName, department, faculty, academicYear, officialEmail, academicStatus, registrationStatus}` | Found. `officialEmail` is `null` if none is on file. |
| 404 | `{"error":"student_not_found"}` | The Registrar positively says no such student. A bare 404 without this body is treated as a failure. |
| 400 | `{"error":"invalid_request"}` | Malformed request |
| 401 | `{"error":"unauthorized"}` | Bad key |
| 503 | `{"error":"service_unavailable"}` | Registrar down. The Main Backend never treats a failure as "not found" or as success. |

## Fields (all UNCONFIRMED until ICT answers)
`academicStatus` demo values: ACTIVE, PROBATION, SUSPENDED, DISMISSED, WITHDRAWN, GRADUATED. `registrationStatus` demo values: REGISTERED, NOT_REGISTERED.
The Main Backend treats both as opaque text; which values qualify is configuration (Phase 2), not code.

## Demo-only controls (Mock Registrar only; the real API has no such thing)
`GET/PUT /demo/outage` with `{"enabled":true|false}` switches a simulated outage on/off.

## Demo students (fictional; IDs start with DEMO, emails end in `.invalid`)
| ID | Scenario |
|---|---|
| DEMO0001 | Eligible (ACTIVE, REGISTERED) |
| DEMO0002 | Ineligible: DISMISSED |
| DEMO0003 | Eligible student; use with a **closed registration period** |
| DEMO0004 | Eligible student; use to test **duplicate applications** |
| DEMO0005 | Eligible student; use with the **outage switch** |
| DEMO0006 | **No university email** on file (never receives a code) |
| DEMO0007 | GRADUATED |
| DEMO0008 | WITHDRAWN, NOT_REGISTERED |
| DEMO0009 | SUSPENDED, NOT_REGISTERED |
| DEMO0010 | ACTIVE but NOT_REGISTERED this semester |
| DEMO0011 | PROBATION |
| DEMO0012-0020 | Ordinary active students across faculties and years |
| DEMO9999, DEMO0021 | **Do not exist** (404) |
