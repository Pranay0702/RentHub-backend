package com.rentHub.admin.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AdminVerificationRequestResponse {
    private UUID requestId;
    private UUID userId;
    private String fullName;
    private String email;
    private String phone;
    private String documentType;
    private String role;
    /** Authenticated admin endpoint that streams the private file. */
    private String documentUrl;
    private String status;
    private LocalDateTime submittedAt;
}
