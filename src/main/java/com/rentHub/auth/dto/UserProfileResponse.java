package com.rentHub.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class UserProfileResponse {
    private UUID id;
    private String fullName;
    /** Only present on the user's own profile. */
    private String email;
    /** Hidden (null) from viewers who have no reason to call this person. */
    private String phone;
    private String role;
    private String bio;
    private String university;
    private String businessName;
    private boolean verified;
    private String profileImage;
    private String bannerImage;
    private LocalDateTime createdAt;
}
