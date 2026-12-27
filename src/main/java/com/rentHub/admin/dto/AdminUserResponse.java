package com.rentHub.admin.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AdminUserResponse {
    private UUID id;
    private String fullName;
    private String email;
    private String phone;
    private String role;
    private boolean verified;
    private boolean active;
    private LocalDateTime createdAt;
    private long bookingCount;
    private String verificationStatus;
}
