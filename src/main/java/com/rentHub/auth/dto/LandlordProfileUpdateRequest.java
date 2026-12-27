package com.rentHub.auth.dto;

import lombok.Data;

@Data
public class LandlordProfileUpdateRequest {
    private String businessName;
    private String address;
    private String citizenshipNumber;
}
