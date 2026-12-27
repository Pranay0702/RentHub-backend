package com.rentHub.college.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class CollegeDistanceResponse {
    private UUID collegeId;
    private String collegeName;
    private String city;
    private Double distanceKm;
    private Integer estimatedWalkMinutes;
}
