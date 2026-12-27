package com.rentHub.college.service;

import com.rentHub.college.dto.CityResponse;
import org.springframework.cache.annotation.Cacheable;
import com.rentHub.college.dto.CollegeDistanceResponse;
import com.rentHub.college.entity.College;
import com.rentHub.college.repository.CollegeRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CollegeService {

    private final CollegeRepository collegeRepository;
    private final PropertyRepository propertyRepository;

    @Cacheable(value = "colleges", sync = true)
    public List<College> all() {
        return collegeRepository.findAllByOrderByNameAsc();
    }

    @Cacheable(value = "cities", sync = true)
    public List<CityResponse> cities() {
        return collegeRepository.findCities().stream()
                .map(c -> new CityResponse(c.getName(), c.getLatitude(), c.getLongitude())).toList();
    }

    @Transactional(readOnly = true)
    public List<CollegeDistanceResponse> distancesForProperty(UUID propertyId) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        return all().stream()
                .map(c -> CollegeDistanceResponse.builder()
                        .collegeId(c.getId())
                        .collegeName(c.getName())
                        .city(c.getCity())
                        .distanceKm(property.getLatitude() != null && property.getLongitude() != null
                                ? GeoUtils.distanceKm(property.getLatitude(), property.getLongitude(),
                                c.getLatitude(), c.getLongitude())
                                : null)
                        .estimatedWalkMinutes(estimateWalk(property, c))
                        .build())
                .sorted(Comparator.comparing(CollegeDistanceResponse::getDistanceKm,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    private Integer estimateWalk(Property property, College college) {
        if (property.getLatitude() == null || property.getLongitude() == null) return null;
        double km = GeoUtils.distanceKm(property.getLatitude(), property.getLongitude(),
                college.getLatitude(), college.getLongitude());
        return (int) Math.round((km / 5.0) * 60);
    }
}
