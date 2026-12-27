package com.rentHub.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class ReportRequest {
    @NotNull private UUID propertyId;
    @NotBlank private String reason;
}
