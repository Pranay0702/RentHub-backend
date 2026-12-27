package com.rentHub.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class LandlordProfileResponse {
    private UUID id;
    private UUID userId;
    private String citizenshipNumber;
    private String businessName;
    private String address;
    private String verificationStatus;
    private BigDecimal rating;
    private Integer totalProperties;
}
