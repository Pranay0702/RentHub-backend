package com.rentHub.lease.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class LeaseAgreementResponse {
    private UUID id;
    private UUID bookingId;
    private UUID propertyId;
    private String propertyTitle;
    private String propertyAddress;
    private String roomLabel;
    private String studentName;
    private String landlordName;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal monthlyRent;
    private BigDecimal securityDeposit;
    private String terms;
    private boolean signedByStudent;
    private boolean signedByLandlord;
    private LocalDateTime studentSignedAt;
    private LocalDateTime landlordSignedAt;
    private LocalDateTime createdAt;
}
