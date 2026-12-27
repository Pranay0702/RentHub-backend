package com.rentHub.auth.dto;

import com.rentHub.auth.entity.User;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class RegisterRequest {
    @NotBlank(message = "Full name is required") @Size(max = 255)
    private String fullName;

    @NotBlank(message = "Email is required") @Email(message = "Invalid email address") @Size(max = 255)
    private String email;

    /** BCrypt only reads the first 72 bytes, so longer passwords are refused rather than silently cut. */
    @NotBlank(message = "Password is required")
    @Size(min = 6, max = 72, message = "must be between 6 and 72 characters")
    private String password;

    @Pattern(regexp = "^$|^\\+?[0-9][0-9 -]{6,18}$", message = "Invalid phone number")
    private String phone;

    @NotNull(message = "Role is required")
    private User.Role role;

    private String collegeName;
    private String course;
    private String preferredLocation;
    @PositiveOrZero private BigDecimal budgetMin;
    @PositiveOrZero private BigDecimal budgetMax;
    private String businessName;
    private String citizenshipNumber;
}
