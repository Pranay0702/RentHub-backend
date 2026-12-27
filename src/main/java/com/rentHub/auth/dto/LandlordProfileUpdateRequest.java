package com.rentHub.auth.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LandlordProfileUpdateRequest {
    @Size(max = 255)
    private String businessName;
    @Size(max = 500)
    private String address;
    @Size(max = 100)
    private String citizenshipNumber;
}
