package com.dbu.noncafe.registration;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/** The student's own application. Phone and bank account are masked; internal staff notes are never included. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MyRegistrationDto(String reference, String status, Instant submittedAt, String bankVerification,
                                String cafeAccess, String network, String phoneMasked, String bankMasked,
                                String correctionReason, String decisionReason,
                                List<DocumentDto> documents, List<HistoryDto> history) {
    public record DocumentDto(String name, String type, long sizeBytes) {}

    public record HistoryDto(String status, Instant at, String reason) {}
}
