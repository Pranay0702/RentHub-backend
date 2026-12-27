package com.rentHub.booking.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class TenancyNoticeResponse {
    private UUID id;
    private UUID bookingId;
    private String message;
    private int noticeDays;
    private LocalDate vacateDate;
    private String status;
    private LocalDateTime createdAt;
}
