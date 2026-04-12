package com.rentHub.booking.dto;

import com.rentHub.booking.entity.Booking;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class BookingRequest {
    @NotNull(message = "Property ID is required")
    private Long propertyId;

    @NotNull(message = "Move-in date is required")
    @Future(message = "Move-in date must be in the future")
    private LocalDate moveInDate;

    private String message;
}
