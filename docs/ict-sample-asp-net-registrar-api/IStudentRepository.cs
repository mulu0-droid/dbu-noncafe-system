namespace DbuRegistrarApi;

// The ONLY place that knows how student data is stored.
// To connect the real database later, write a new class that implements
// this interface (read-only queries) and swap one line in Program.cs.
public interface IStudentRepository
{
    Task<StudentRecord?> FindByStudentIdAsync(string studentId, CancellationToken ct);
}
