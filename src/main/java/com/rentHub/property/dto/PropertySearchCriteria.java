package com.rentHub.property.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Query-string filters for the public property search. */
@Data
public class PropertySearchCriteria {
    private String city;
    private String area;
    private String type;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private Integer minBedrooms;
    private Integer minBathrooms;
    private String furnishing;
    private String keyword;
    private String gender;
    /** Comma-separated; a listing must have every one of them. */
    private List<UUID> amenityIds;
    private UUID collegeId;
    private Double maxDistanceKm;
    /** Map area. Used only when all four sides are given. */
    private BigDecimal south;
    private BigDecimal west;
    private BigDecimal north;
    private BigDecimal east;
    private String sort;
    private int page = 0;
    private int size = 12;

    public boolean hasFilters() {
        return notBlank(city) || notBlank(area) || notBlank(type) || notBlank(keyword) || notBlank(gender)
                || notBlank(furnishing) || minPrice != null || maxPrice != null || minBedrooms != null
                || minBathrooms != null || collegeId != null || (amenityIds != null && !amenityIds.isEmpty());
    }

    public boolean hasMapArea() {
        return south != null && west != null && north != null && east != null;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
