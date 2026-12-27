package com.rentHub.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {
    @NotBlank(message = "Reset token is required")
    @Size(max = 100)
    private String token;

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
    private String newPassword;
}
