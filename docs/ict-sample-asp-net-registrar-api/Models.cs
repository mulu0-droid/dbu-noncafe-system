namespace DbuRegistrarApi;

// What the API returns. Only the five fields we agreed to request.
// Field names/values are SAMPLE; ICT must confirm the real ones.
public record StudentRecord(
    string StudentId,
    string FullName,
    string Department,
    string OfficialEmail,
    string AcademicStatus);

public record LookupRequest(string? StudentId);
