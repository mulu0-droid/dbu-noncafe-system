namespace DbuRegistrarApi;

// MOCK DATA ONLY. Fictional people. Not DBU's database.
public class MockStudentRepository : IStudentRepository
{
    private static readonly Dictionary<string, StudentRecord> Data =
        new(StringComparer.OrdinalIgnoreCase)
        {
            ["TEST/0001/15"] = new("TEST/0001/15", "Sample Student One", "Computer Science", "student1@example.edu", "Active"),
            ["TEST/0002/15"] = new("TEST/0002/15", "Sample Student Two", "Accounting", "student2@example.edu", "Active"),
            ["TEST/0003/14"] = new("TEST/0003/14", "Sample Student Three", "Biology", "student3@example.edu", "Withdrawn"),
            ["TEST/0004/12"] = new("TEST/0004/12", "Sample Student Four", "Economics", "student4@example.edu", "Graduated"),
        };

    public Task<StudentRecord?> FindByStudentIdAsync(string studentId, CancellationToken ct)
        => Task.FromResult(Data.TryGetValue(studentId, out var s) ? s : null);
}
