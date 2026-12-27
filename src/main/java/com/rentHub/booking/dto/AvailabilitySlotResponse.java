package com.rentHub.booking.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AvailabilitySlotResponse {
    private String slotDate;
    private String date;
    private String status;
}
