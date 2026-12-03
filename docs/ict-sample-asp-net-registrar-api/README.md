# DBU Registrar API (sample / mock version)

**Status:** design prototype using mock data. Not connected to any DBU database. Untested against real infrastructure.

## Run locally
    dotnet run
    curl -k -X POST https://localhost:5001/api/v1/students/lookup \
      -H "Content-Type: application/json" \
      -H "X-Api-Key: dev-only-sample-key-DO-NOT-USE-IN-PRODUCTION" \
      -d '{"studentId":"TEST/0001/15"}'
(The port is printed when it starts.) Without the key you get 401; unknown ID gives 404.

## The one endpoint (our proposal, not an existing DBU API)
`POST /api/v1/students/lookup` with `{"studentId":"..."}` returns studentId, fullName, department, officialEmail, academicStatus in ONE call (one record, one purpose, fewer round trips). `GET /health` returns no student data.

## Recommended authentication (for ICT to review)
1. **HTTPS only**, with a valid certificate.
2. **API key per client** in the `X-Api-Key` header. Generate with `openssl rand -base64 32`. ICT stores only its SHA-256 hash (this prototype does). Our Spring Boot backend keeps the key in an environment variable or secret store, never in the frontend or Git.
3. **Network restriction:** the API accepts calls only from our backend server's IP / internal network. The React frontend never calls this API.
4. **Rate limiting** (included) and **audit logging** (included, no personal data in logs).
5. **Read-only database account** with access to only the five fields.
6. **Upgrade option** if ICT prefers: mutual TLS, or OAuth2 client-credentials with short-lived tokens. The API key is the simplest option that is still reasonable for an internal service.
Key rotation: support two active keys at once (the config already accepts a list), so keys can be replaced without downtime.

## Connecting the real database later
1. Write `SqlStudentRepository : IStudentRepository` with one parameterized SELECT (never string-concatenated SQL).
2. Change one line in `Program.cs` to register it.
3. Put the connection string in a secret/environment variable, not in source.

## What we need from ICT before connecting
**Information**
- Database type and version (SQL Server, MySQL, Oracle, other) and where it runs
- Table/view names and column names for the five fields; which column holds the official email
- The real student ID format, and the list of possible academic status values and their meanings
- .NET version/runtime on the VM, and whether ASP.NET Core is allowed
- Who hosts, deploys, and maintains the API; the URL it will have
**Access and permissions**
- A read-only DB account (SELECT only, preferably on a view with just these fields)
- Written approval to expose these fields to our system (privacy/data-sharing, and whether Bahir Dar University must be consulted)
- A test environment with fake or anonymized data
- The network rule allowing our backend server to reach the API
- Our API key issued securely (not by email/chat in plain text)
**Documentation and support**
- API contract (request/response, error codes) once ICT confirms it
- Expected availability, rate limits, a contact person for outages
- Rules for logging and retaining student data
