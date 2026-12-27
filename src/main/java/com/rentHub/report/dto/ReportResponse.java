package com.rentHub.report.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class ReportResponse {
    private UUID id;
    private UUID propertyId;
    private String propertyTitle;
    private UUID reporterId;
    private String reporterName;
    private String reason;
    private String status;
    private LocalDateTime createdAt;
}
