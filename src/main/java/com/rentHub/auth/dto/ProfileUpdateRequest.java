package com.rentHub.auth.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Null fields are left unchanged; an empty phone or bio clears it. */
@Data
public class ProfileUpdateRequest {
    @Size(max = 255)
    private String fullName;

    @Pattern(regexp = "^$|^\\+?[0-9][0-9 -]{6,18}$", message = "Invalid phone number")
    private String phone;

    @Size(max = 1000, message = "must be 1000 characters or fewer")
    private String bio;
}
