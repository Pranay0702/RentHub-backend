package com.rentHub.auth.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StudentProfileRequest {
    @Size(max = 255)
    private String collegeName;
    @Size(max = 255)
    private String course;
    @Size(max = 255)
    private String preferredLocation;
    @PositiveOrZero private BigDecimal budgetMin;
    @PositiveOrZero private BigDecimal budgetMax;
    @Size(max = 2000)
    private String lifestylePreferences;
}
