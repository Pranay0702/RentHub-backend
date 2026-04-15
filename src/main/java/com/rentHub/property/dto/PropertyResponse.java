package com.rentHub.property.dto;

import com.rentHub.property.entity.Property;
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
        private boolean isPrimary;
        private boolean is360;
    }
}
