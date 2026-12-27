package com.rentHub.property.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.rentHub.property.entity.Property;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Several fields accept a second name used by the web client, e.g. {@code pricePerMonth} for {@code rentAmount}. */
@Data
public class PropertyRequest {
    @NotBlank(message = "Title is required") @Size(max = 255)
    private String title;

    @Size(max = 5000)
    private String description;

    @NotNull(message = "Property type is required") @JsonAlias("type")
    private Property.PropertyType propertyType;

    @NotNull(message = "Monthly rent is required") @DecimalMin(value = "1", message = "Rent must be greater than 0")
    @Digits(integer = 8, fraction = 2, message = "Rent is too large")
    @JsonAlias("pricePerMonth")
    private BigDecimal rentAmount;

    @PositiveOrZero @Digits(integer = 8, fraction = 2)
    private BigDecimal securityDeposit;

    @Size(max = 255)
    private String city;

    @Size(max = 255) @JsonAlias("district")
    private String area;

    @JsonAlias("address")
    private String fullAddress;

    @DecimalMin("-90") @DecimalMax("90")
    private BigDecimal latitude;

    @DecimalMin("-180") @DecimalMax("180")
    private BigDecimal longitude;

    @Min(value = 1, message = "Bedrooms must be at least 1") @Max(100)
    private Integer bedrooms;

    @Min(value = 1, message = "Bathrooms must be at least 1") @Max(100) @JsonAlias("bathrooms")
    private Integer bathroomCount;

    /** Rentable units. Ignored once individual rooms are listed, because they are then counted instead. */
    @Min(1) @Max(500)
    private Integer totalRooms;

    @PositiveOrZero
    private Integer areaSqFt;

    private Property.FurnishingStatus furnishingStatus;
    private Property.GenderPreference genderPreference;

    @Size(max = 5000)
    private String rules;

    private List<UUID> amenityIds;
}
