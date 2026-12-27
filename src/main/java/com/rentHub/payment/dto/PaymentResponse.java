package com.rentHub.payment.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class PaymentResponse {
    private UUID id;
    private UUID bookingId;
    private String propertyTitle;
    private String payerName;
    private Integer monthNumber;
    private LocalDate dueDate;
    private BigDecimal amount;
    private String paymentMethod;
    private String paymentStatus;
    private String transactionReference;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}
