package com.rentHub.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AuthResponse {
    private String token;
    private UUID userId;
    private String email;
    private String fullName;
    private String role;
    private String phone;
    private String bio;
    private String profileImage;
    private String bannerImage;
    private boolean verified;
    private LocalDateTime createdAt;
}
