package com.rentHub.booking.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class BookingRequest {
    @NotNull private UUID propertyId;
    private UUID roomId;
    @NotNull @Future(message = "must be after today") private LocalDate moveInDate;
    @NotNull @Min(1) @Max(24) private Integer durationMonths;
    @Size(max = 1000) private String message;
}
