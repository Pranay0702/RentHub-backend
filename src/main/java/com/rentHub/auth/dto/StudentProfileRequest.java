package com.rentHub.auth.dto;

import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StudentProfileRequest {
    private String collegeName;
    private String course;
    private String preferredLocation;
    @PositiveOrZero private BigDecimal budgetMin;
    @PositiveOrZero private BigDecimal budgetMax;
    private String lifestylePreferences;
}
