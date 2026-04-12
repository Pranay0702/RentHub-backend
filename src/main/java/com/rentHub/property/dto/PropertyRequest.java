package com.rentHub.property.dto;

import com.rentHub.property.entity.Property;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// ---- Request: Create / Update Property ----
@Data
public class PropertyRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotNull(message = "Property type is required")
    private Property.PropertyType type;

    @NotNull(message = "Price per month is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Price must be positive")
    private BigDecimal pricePerMonth;

    @NotBlank(message = "Address is required")
    private String address;

    @NotBlank(message = "City is required")
    private String city;

    @NotBlank(message = "District is required")
    private String district;

    private Double latitude;
    private Double longitude;

    private Integer bedrooms;
    private Integer bathrooms;
    private Double areaSqFt;

    // Comma-separated: "WiFi,Water,Parking"
    private String amenities;
}
