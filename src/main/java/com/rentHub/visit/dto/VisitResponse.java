package com.rentHub.visit.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class VisitResponse {
    private UUID id;
    private UUID propertyId;
    private String propertyTitle;
    private String propertyAddress;
    private String propertyImage;
    private Instant visitAt;
    private String status;
    private String studentNote;
    private String landlordNote;
    private UUID studentId;
    private String studentName;
    private String studentImage;
    private boolean studentVerified;
    private UUID landlordId;
    private String landlordName;
    /** The other person's number, given once the visit is accepted. */
    private String contactPhone;
}
