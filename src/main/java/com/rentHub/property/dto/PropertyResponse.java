package com.rentHub.property.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class PropertyResponse {
    private Long id;
    private String title;
    private String description;
    private String type;
    private BigDecimal pricePerMonth;
    private String address;
    private String city;
    private String district;
    private Double latitude;
    private Double longitude;
    private Integer bedrooms;
    private Integer bathrooms;
    private Double areaSqFt;
    private List<String> amenities;
    private String status;
    private Long landlordId;
    private String landlordName;
    private String landlordPhone;
    private List<ImageDto> images;
    private LocalDateTime createdAt;

    @Data
    @Builder
    public static class ImageDto {
        private Long id;
        private String imageUrl;

        // Fix: Jackson strips 'is' prefix from boolean getters -> must force correct JSON key
        @JsonProperty("isPrimary")
        private boolean isPrimary;

        @JsonProperty("is360")
        private boolean is360;
    }
}
