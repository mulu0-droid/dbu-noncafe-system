using System.Security.Cryptography;
using System.Text;

namespace DbuRegistrarApi;

// Checks the X-Api-Key header. The server stores only SHA-256 HASHES of keys,
// so a leaked config file does not reveal usable keys.
public class ApiKeyMiddleware
{
    private readonly RequestDelegate _next;
    private readonly List<(string Name, byte[] Hash)> _clients;

    public ApiKeyMiddleware(RequestDelegate next, IConfiguration config)
    {
        _next = next;
        _clients = config.GetSection("ApiClients").GetChildren()
            .Select(c => (c["ClientName"] ?? "unknown", Convert.FromHexString(c["KeySha256Hex"] ?? "")))
            .ToList();
    }

    public async Task InvokeAsync(HttpContext ctx)
    {
        if (ctx.Request.Path.StartsWithSegments("/health")) { await _next(ctx); return; }

        var supplied = ctx.Request.Headers["X-Api-Key"].ToString();
        if (!string.IsNullOrEmpty(supplied))
        {
            var suppliedHash = SHA256.HashData(Encoding.UTF8.GetBytes(supplied));
            foreach (var (name, hash) in _clients)
            {
                if (CryptographicOperations.FixedTimeEquals(suppliedHash, hash))
                {
                    ctx.Items["ClientName"] = name;
                    await _next(ctx);
                    return;
                }
            }
        }
        ctx.Response.StatusCode = StatusCodes.Status401Unauthorized;
        await ctx.Response.WriteAsJsonAsync(new { error = "unauthorized" });
    }
}
