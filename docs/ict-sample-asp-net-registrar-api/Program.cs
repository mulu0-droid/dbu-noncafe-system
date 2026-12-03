using System.Text.RegularExpressions;
using System.Threading.RateLimiting;
using DbuRegistrarApi;

var builder = WebApplication.CreateBuilder(args);

// MOCK repository. Replace with the real, read-only implementation once ICT provides DB details.
builder.Services.AddSingleton<IStudentRepository, MockStudentRepository>();

// Limit requests per caller IP to slow down ID-guessing (enumeration).
builder.Services.AddRateLimiter(o =>
{
    o.RejectionStatusCode = StatusCodes.Status429TooManyRequests;
    o.GlobalLimiter = PartitionedRateLimiter.Create<HttpContext, string>(ctx =>
        RateLimitPartition.GetFixedWindowLimiter(
            ctx.Connection.RemoteIpAddress?.ToString() ?? "unknown",
            _ => new FixedWindowRateLimiterOptions { PermitLimit = 60, Window = TimeSpan.FromMinutes(1) }));
});

var app = builder.Build();

app.UseHttpsRedirection();
app.UseRateLimiter();
app.UseMiddleware<ApiKeyMiddleware>();

// Generic ID check only. ICT must confirm the real DBU ID format.
var idPattern = new Regex(@"^[A-Za-z0-9/\-_.]{3,32}$", RegexOptions.Compiled);

app.MapGet("/health", () => Results.Ok(new { status = "ok" })); // no student data

// POST (not GET) so the student ID is not placed in the URL and web server logs.
app.MapPost("/api/v1/students/lookup",
    async (LookupRequest req, IStudentRepository repo, ILogger<Program> log, HttpContext ctx, CancellationToken ct) =>
{
    if (req.StudentId is null || !idPattern.IsMatch(req.StudentId))
        return Results.BadRequest(new { error = "invalid_student_id" });

    var student = await repo.FindByStudentIdAsync(req.StudentId, ct);

    // Audit log: who asked and whether it was found. No names or emails logged.
    log.LogInformation("Lookup by {Client}, found={Found}", ctx.Items["ClientName"], student is not null);

    return student is null
        ? Results.NotFound(new { error = "student_not_found" })
        : Results.Ok(student);
});

app.Run();
