package com.rentHub.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class StudentProfileResponse {
    private UUID id;
    private UUID userId;
    private String collegeName;
    private String course;
    private String preferredLocation;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private String lifestylePreferences;
}
