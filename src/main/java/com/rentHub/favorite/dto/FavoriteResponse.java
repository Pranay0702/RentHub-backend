package com.rentHub.favorite.dto;

import com.rentHub.property.dto.PropertyResponse;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class FavoriteResponse {
    private UUID id;
    private UUID propertyId;
    private PropertyResponse property;
    private LocalDateTime createdAt;

    /** Flattened for list UIs */
    private String propertyTitle;
    private String propertyAddress;
    private String propertyCity;
    private java.math.BigDecimal pricePerMonth;
    private String primaryImageUrl;
}
