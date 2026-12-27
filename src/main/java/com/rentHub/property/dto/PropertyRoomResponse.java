package com.rentHub.property.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class PropertyRoomResponse {
    private UUID id;
    private UUID propertyId;
    private String roomLabel;
    private String roomNumber;
    private String floorLabel;
    private BigDecimal rentAmount;
    private BigDecimal effectiveRent;
    private String description;
    private String availabilityStatus;
    private boolean active;
}
