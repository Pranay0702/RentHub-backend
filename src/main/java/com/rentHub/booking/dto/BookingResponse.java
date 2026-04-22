package com.rentHub.booking.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class BookingResponse {
    private Long id;
    private Long studentId;
    private String studentName;
    private String studentPhone;
    private Long propertyId;
    private String propertyTitle;
    private String propertyAddress;
    private String propertyImage;
    private String studentImage;
    private LocalDate moveInDate;
    private String message;
    private String status;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
}
