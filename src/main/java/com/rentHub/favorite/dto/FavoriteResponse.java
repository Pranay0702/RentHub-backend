package com.rentHub.favorite.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FavoriteResponse {
    private Long id;
    private Long propertyId;
    private String propertyTitle;
    private String propertyAddress;
    private String propertyCity;
    private BigDecimal pricePerMonth;
    private String primaryImageUrl;
    private String propertyType;
    private String propertyStatus;
    private LocalDateTime savedAt;
}