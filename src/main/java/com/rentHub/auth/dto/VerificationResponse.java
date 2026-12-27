package com.rentHub.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class VerificationResponse {
    private UUID id;
    private UUID userId;
    private String documentType;
    /** NOT_SUBMITTED, PENDING, APPROVED or REJECTED */
    private String status;
    private String reviewNote;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
}
