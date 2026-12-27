package com.rentHub.property.dto;

import com.rentHub.property.entity.Amenity;

import java.util.UUID;

public record AmenityResponse(UUID id, String name) {
    public static AmenityResponse from(Amenity amenity) {
        return new AmenityResponse(amenity.getId(), amenity.getName());
    }
}
