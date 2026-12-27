package com.rentHub.roommate.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class RoommateProfileResponse {
    private UUID id;
    private UUID userId;
    private String fullName;
    private String profileImage;
    private boolean verified;
    private String collegeName;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private String preferredCity;
    private String genderPreference;
    private String lifestyleNotes;
    private boolean active;
    /** 0-100, or null until the viewer has saved a roommate profile. */
    private Integer matchScore;
}
