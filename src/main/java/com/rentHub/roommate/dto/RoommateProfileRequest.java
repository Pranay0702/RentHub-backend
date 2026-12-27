package com.rentHub.roommate.dto;

import com.rentHub.property.entity.Property;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class RoommateProfileRequest {
    @PositiveOrZero private BigDecimal budgetMin;
    @PositiveOrZero private BigDecimal budgetMax;
    private String preferredCity;
    private Property.GenderPreference genderPreference;
    @Size(max = 2000) private String lifestyleNotes;
}
