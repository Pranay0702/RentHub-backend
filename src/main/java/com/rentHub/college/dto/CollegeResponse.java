package com.rentHub.college.dto;

import com.rentHub.college.entity.College;

import java.math.BigDecimal;
import java.util.UUID;

public record CollegeResponse(UUID id, String name, String city, BigDecimal latitude, BigDecimal longitude) {
    public static CollegeResponse from(College c) {
        return new CollegeResponse(c.getId(), c.getName(), c.getCity(), c.getLatitude(), c.getLongitude());
    }
}
