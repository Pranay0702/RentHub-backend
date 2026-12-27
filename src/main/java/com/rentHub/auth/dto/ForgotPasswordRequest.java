package com.rentHub.auth.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ForgotPasswordRequest {
    @NotBlank(message = "Email is required") @Email(message = "Invalid email address")
    @Size(max = 255)
    private String email;
}
