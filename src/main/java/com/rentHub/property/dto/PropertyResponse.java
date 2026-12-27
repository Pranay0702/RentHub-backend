package com.rentHub.property.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class PropertyResponse {

    private UUID id;
    private String title;
    private String description;
    private String propertyType;
    /** Alias for frontend compatibility */
    private String type;
    private BigDecimal rentAmount;
    /** Alias for frontend compatibility */
    private BigDecimal pricePerMonth;
    private BigDecimal securityDeposit;
    private String city;
    private String area;
    private String fullAddress;
    /** Alias for frontend compatibility */
    private String address;
    private String district;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Integer totalRooms;
    private Integer availableRooms;
    private Integer bathroomCount;
    /** Alias for frontend compatibility */
    private Integer bathrooms;
    private Integer areaSqFt;
    private Integer bedrooms;
    private String furnishingStatus;
    private String availabilityStatus;
    /** Alias */
    private String status;
    private String genderPreference;
    private String rules;
    private UUID landlordId;
    private String landlordName;
    private String landlordImage;
    private String landlordPhone;
    private boolean landlordVerified;
    private boolean active;
    private boolean adminRejected;
    private String adminRejectionNote;
    private List<String> amenities;
    /** Lets the edit form tick the boxes; {@link #amenities} holds the display names. */
    private List<UUID> amenityIds;
    private List<ImageDto> images;
    private List<VideoDto> videos;
    private List<Tour360Dto> tours360;
    private List<PropertyRoomResponse> rooms;
    private Integer availableRoomCount;
    private Integer totalRoomCount;
    private Double nearestCollegeKm;
    private String nearestCollegeName;
    private long viewCount;
    /** Set on personalised recommendations only. */
    private String recommendationReason;
    private LocalDateTime createdAt;

    @Data
    @Builder
    public static class ImageDto {
        private UUID id;
        private String imageUrl;
        private boolean cover;
        private boolean primary;
        private boolean is360;
    }

    @Data
    @Builder
    public static class VideoDto {
        private UUID id;
        private String videoUrl;
    }

    @Data
    @Builder
    public static class Tour360Dto {
        private UUID id;
        private String tourUrl;
        private String thumbnailUrl;
    }
}
