package com.dbu.noncafe.review;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ReviewDtos {
    private ReviewDtos() {}

    public record PageDto<T>(List<T> items, int page, int size, long total) {}

    public record QueueItem(String id, String reference, String studentId, String studentName, String department,
                            String status, String cafeAccess, String bankVerification, Instant submittedAt) {}

    public record DocumentRow(String id, String name, String type, long sizeBytes) {}

    public record HistoryRow(String from, String to, String actorType, String actorId, String reason, Instant at) {}

    public record SyncInfo(String status, int attempts, String lastError, Instant nextAttemptAt) {}

    /** What this staff member may do with this application right now. The UI only hides buttons; the backend enforces it. */
    public record Capabilities(boolean canRequestCorrection, boolean canDecide, boolean canRetrySync, boolean canSetBank,
                               boolean canViewDocuments) {}

    public record Detail(String id, String reference, String studentId, String studentName, String department,
                         String faculty, Integer academicYear, String status, String cafeAccess, String bankVerification,
                         String network, String phone, String bankAccount, int termsVersion, Instant termsAcceptedAt,
                         Instant submittedAt, String correctionReason, String decisionReason, String decidedBy,
                         Instant decidedAt, boolean decidedUnderDelegation, List<DocumentRow> documents,
                         List<HistoryRow> history, SyncInfo sync, Capabilities capabilities) {}

    public record CorrectionRequest(@NotBlank @Size(min = 5, max = 500) String reason) {}

    public record DecisionRequest(@NotBlank String decision, @Size(max = 500) String reason) {}

    public record BankRequest(@NotBlank String outcome) {}

    public record DocumentContent(byte[] bytes, String contentType, String filename) {}
}
