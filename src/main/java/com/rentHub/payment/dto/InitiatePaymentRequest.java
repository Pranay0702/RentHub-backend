package com.rentHub.payment.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class InitiatePaymentRequest {
    @NotNull(message = "Booking is required")
    private UUID bookingId;

    /** The month the student saw on screen. Refused if it was paid in the meantime. */
    private Integer monthNumber;

    /** CASH, ESEWA or KHALTI */
    @NotBlank(message = "Payment method is required")
    @Size(max = 20)
    private String paymentMethod;
}
