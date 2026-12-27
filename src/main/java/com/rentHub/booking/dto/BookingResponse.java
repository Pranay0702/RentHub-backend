package com.rentHub.booking.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class BookingResponse {
    private UUID id;
    private UUID propertyId;
    private UUID roomId;
    private String roomLabel;
    private String propertyTitle;
    private String propertyAddress;
    private String propertyImage;
    private UUID landlordId;
    private String landlordName;
    private UUID studentId;
    private String studentName;
    private String studentPhone;
    private String studentImage;
    private boolean studentVerified;
    private String bookingStatus;
    private String status;
    private LocalDate moveInDate;
    private LocalDate leaseEndDate;
    private Integer durationMonths;
    private TenancyNoticeResponse activeNotice;
    private BigDecimal bookingAmount;
    private BigDecimal totalAmount;
    private int paidMonths;
    /** The month to pay next and its due date, or null when nothing is owed. */
    private Integer nextPaymentMonth;
    private LocalDate nextPaymentDue;
    /** Latest payment attempt for that month (PENDING or FAILED), or null when there was none. */
    private String paymentStatus;
    private String message;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
