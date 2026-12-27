package com.rentHub.property.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.college.entity.College;
import com.rentHub.college.repository.CollegeRepository;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.dto.PropertySearchCriteria;
import com.rentHub.property.entity.*;
import com.rentHub.property.repository.*;
import com.rentHub.property.spec.PropertySpecification;
import com.rentHub.recommendation.entity.SearchHistory;
import com.rentHub.recommendation.repository.SearchHistoryRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Finds listings for the public search and remembers what students look for. */
@Service
@RequiredArgsConstructor
public class PropertySearchService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "rentAmount", "rentAmount",
            "pricePerMonth", "rentAmount",
            "bedrooms", "bedrooms",
            "areaSqFt", "areaSqFt",
            "title", "title");

    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final SearchHistoryRepository searchHistoryRepository;
    private final PropertyMapper propertyMapper;

    @Value("${app.search.default-college-radius-km:25}")
    private double defaultCollegeRadiusKm;

    // Not read-only: a student's filters are saved to search_history, which drives recommendations
    @Transactional
    public Page<PropertyResponse> search(PropertySearchCriteria criteria, String userEmail) {
        College college = collegeOf(criteria);
        int page = Math.max(criteria.getPage(), 0);
        int size = Math.clamp(criteria.getSize(), 1, MAX_PAGE_SIZE);
        Sort sort = parseSort(criteria.getSort());
        Pageable pageable = PageRequest.of(page, size, sort);
        if (page == 0) {
            recordSearch(criteria, userEmail);
        }
        return propertyMapper.toPage(propertyRepository.findAll(matching(criteria, college), pageable), college);
    }

    @Transactional(readOnly = true)
    public long count(PropertySearchCriteria criteria) {
        return propertyRepository.count(matching(criteria, collegeOf(criteria)));
    }

    /** The newest matching homes listed after one moment and up to another. */
    @Transactional(readOnly = true)
    public Page<Property> findListedBetween(PropertySearchCriteria criteria, LocalDateTime after, LocalDateTime until,
                                            int limit) {
        return propertyRepository.findAll(
                matching(criteria, collegeOf(criteria)).and(PropertySpecification.listedBetween(after, until)),
                PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    /** Every open listing that fits the filters. */
    private Specification<Property> matching(PropertySearchCriteria criteria, College college) {
        return Specification.where(PropertySpecification.activeAvailable())
                .and(PropertySpecification.cityContains(criteria.getCity()))
                .and(PropertySpecification.areaContains(criteria.getArea()))
                .and(PropertySpecification.typeEquals(criteria.getType()))
                .and(PropertySpecification.rentBetween(criteria.getMinPrice(), criteria.getMaxPrice()))
                .and(PropertySpecification.atLeast("bedrooms", criteria.getMinBedrooms()))
                .and(PropertySpecification.atLeast("bathroomCount", criteria.getMinBathrooms()))
                .and(PropertySpecification.furnishingEquals(criteria.getFurnishing()))
                .and(PropertySpecification.keyword(criteria.getKeyword()))
                .and(PropertySpecification.hasAllAmenities(criteria.getAmenityIds()))
                .and(PropertySpecification.genderPreference(criteria.getGender()))
                .and(PropertySpecification.insideArea(criteria.getSouth(), criteria.getWest(),
                        criteria.getNorth(), criteria.getEast()))
                .and(college == null ? null : PropertySpecification.near(college, radiusOf(criteria)));
    }

    private College collegeOf(PropertySearchCriteria criteria) {
        if (criteria.getCollegeId() == null) return null;
        return collegeRepository.findById(criteria.getCollegeId())
                .orElseThrow(() -> new ResourceNotFoundException("College not found"));
    }

    private double radiusOf(PropertySearchCriteria criteria) {
        return criteria.getMaxDistanceKm() != null && criteria.getMaxDistanceKm() > 0
                ? criteria.getMaxDistanceKm() : defaultCollegeRadiusKm;
    }

    private void recordSearch(PropertySearchCriteria c, String userEmail) {
        if (userEmail == null || !c.hasFilters()) return;
        userRepository.findByEmail(userEmail).filter(u -> u.getRole() == User.Role.STUDENT).ifPresent(user -> {
            Map<String, Object> filters = new LinkedHashMap<>();
            filters.put("city", c.getCity());
            filters.put("area", c.getArea());
            filters.put("type", c.getType());
            filters.put("minPrice", c.getMinPrice());
            filters.put("maxPrice", c.getMaxPrice());
            filters.put("minBedrooms", c.getMinBedrooms());
            filters.put("keyword", c.getKeyword());
            filters.put("collegeId", c.getCollegeId() != null ? c.getCollegeId().toString() : null);
            filters.put("maxDistanceKm", c.getMaxDistanceKm());
            filters.values().removeIf(v -> v == null || v.toString().isBlank());
            searchHistoryRepository.save(SearchHistory.builder()
                    .user(user)
                    .searchQuery(c.getKeyword())
                    .filters(filters)
                    .build());
        });
    }

    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sortParam.split(",");
        String field = SORT_FIELDS.get(parts[0].trim());
        if (field == null) {
            throw new BadRequestException("Cannot sort by " + parts[0].trim());
        }
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        // The id makes paging stable when several listings share the same value
        return Sort.by(direction, field).and(Sort.by("id"));
    }
}
