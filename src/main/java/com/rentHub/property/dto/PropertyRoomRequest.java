package com.rentHub.property.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PropertyRoomRequest {
    @Size(max = 100)
    private String roomLabel;
    @Size(max = 50)
    private String roomNumber;
    @Size(max = 50)
    private String floorLabel;
    @DecimalMin(value = "1", message = "Rent must be greater than 0") @Digits(integer = 8, fraction = 2)
    private BigDecimal rentAmount;
    private String description;
}
