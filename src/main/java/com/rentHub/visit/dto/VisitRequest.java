package com.rentHub.visit.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
public class VisitRequest {
    @NotNull(message = "Choose a home")
    private UUID propertyId;

    @NotNull(message = "Choose a date and time")
    private Instant visitAt;

    @Size(max = 500)
    private String note;
}
