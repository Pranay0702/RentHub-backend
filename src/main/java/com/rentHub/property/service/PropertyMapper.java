package com.rentHub.property.service;

import com.rentHub.analytics.repository.PropertyViewRepository;
import com.rentHub.college.entity.College;
import com.rentHub.college.service.CollegeService;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.dto.PropertyRoomResponse;
import com.rentHub.property.entity.*;
import com.rentHub.property.repository.*;
import com.rentHub.shared.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/** Turns listings into the shape the web client reads. */
@Component
@RequiredArgsConstructor
public class PropertyMapper {

    private final PropertyRoomRepository propertyRoomRepository;
    private final PropertyViewRepository propertyViewRepository;
    private final PropertyRoomService propertyRoomService;
    private final CollegeService collegeService;

    public Page<PropertyResponse> toPage(Page<Property> page, College college) {
        return new PageImpl<>(toResponses(page.getContent(), college), page.getPageable(), page.getTotalElements());
    }

    /** Reads the rooms and view counts of all listings together, so a page needs the same few queries at any size. */
    public List<PropertyResponse> toResponses(List<Property> properties, College referenceCollege) {
        if (properties.isEmpty()) return List.of();
        List<UUID> ids = properties.stream().map(Property::getId).toList();
        Map<UUID, List<PropertyRoom>> rooms = propertyRoomRepository
                .findByProperty_IdInAndActiveTrueOrderByRoomLabelAsc(ids).stream()
                .collect(Collectors.groupingBy(r -> r.getProperty().getId()));
        Map<UUID, Long> views = propertyViewRepository.countByPropertyIds(ids).stream()
                .collect(Collectors.toMap(row -> (UUID) row[0], row -> (Long) row[1]));
        return properties.stream()
                .map(p -> toResponse(p, referenceCollege, false,
                        rooms.getOrDefault(p.getId(), List.of()), views.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    public PropertyResponse toResponse(Property p, College referenceCollege, boolean includeDetails) {
        return toResponse(p, referenceCollege, includeDetails,
                propertyRoomRepository.findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(p.getId()),
                propertyViewRepository.countByProperty_Id(p.getId()));
    }

    private PropertyResponse toResponse(Property p, College referenceCollege, boolean includeDetails,
                                        List<PropertyRoom> propertyRooms, long viewCount) {
        List<PropertyResponse.ImageDto> imageDtos = p.getImages().stream()
                .map(img -> PropertyResponse.ImageDto.builder()
                        .id(img.getId())
                        .imageUrl(img.getImageUrl())
                        .cover(img.isCover())
                        .build())
                .collect(Collectors.toList());

        List<PropertyResponse.Tour360Dto> tourDtos = p.getTours360().stream()
                .map(t -> PropertyResponse.Tour360Dto.builder()
                        .id(t.getId())
                        .tourUrl(t.getTourUrl())
                        .thumbnailUrl(t.getThumbnailUrl())
                        .build())
                .collect(Collectors.toList());

        Double nearestKm = null;
        String nearestName = null;
        if (p.getLatitude() != null && p.getLongitude() != null) {
            College ref = referenceCollege;
            if (ref == null) {
                ref = collegeService.all().stream()
                        .min(Comparator.comparingDouble(c -> GeoUtils.distanceKm(
                                p.getLatitude(), p.getLongitude(), c.getLatitude(), c.getLongitude())))
                        .orElse(null);
            }
            if (ref != null) {
                nearestKm = GeoUtils.distanceKm(p.getLatitude(), p.getLongitude(), ref.getLatitude(), ref.getLongitude());
                nearestName = ref.getName();
            }
        }

        boolean wholeUnit = propertyRooms.isEmpty();
        int totalRooms = wholeUnit ? Math.max(intOrZero(p.getTotalRooms()), 1) : propertyRooms.size();
        int availableRooms = wholeUnit
                ? (p.getAvailabilityStatus() == Property.AvailabilityStatus.AVAILABLE ? totalRooms : 0)
                : (int) propertyRooms.stream()
                        .filter(r -> r.getAvailabilityStatus() == Property.AvailabilityStatus.AVAILABLE).count();
        String avail = p.getAvailabilityStatus() == Property.AvailabilityStatus.RESERVED
                ? "RESERVED" : resolveListingStatus(availableRooms, totalRooms);

        List<PropertyRoomResponse> roomDtos = includeDetails
                ? propertyRooms.stream().map(propertyRoomService::toResponse).collect(Collectors.toList())
                : List.of();

        return PropertyResponse.builder()
                .id(p.getId())
                .title(p.getTitle())
                .description(p.getDescription())
                .propertyType(p.getPropertyType() != null ? p.getPropertyType().name() : null)
                .pricePerMonth(p.getRentAmount())
                .securityDeposit(p.getSecurityDeposit())
                .city(p.getCity())
                .address(p.getFullAddress())
                .district(p.getArea())
                .latitude(p.getLatitude())
                .longitude(p.getLongitude())
                .bathrooms(p.getBathroomCount())
                .areaSqFt(p.getAreaSqFt())
                .bedrooms(p.getBedrooms())
                .furnishingStatus(p.getFurnishingStatus() != null ? p.getFurnishingStatus().name() : null)
                .status(avail)
                .genderPreference(p.getGenderPreference() != null ? p.getGenderPreference().name() : null)
                .rules(p.getRules())
                .landlordId(p.getLandlord().getId())
                .landlordName(p.getLandlord().getFullName())
                .landlordImage(p.getLandlord().getProfileImage())
                .landlordPhone(includeDetails ? p.getLandlord().getPhone() : null) // lists are public
                .landlordVerified(p.getLandlord().isVerified())
                .active(p.isActive())
                .adminRejected(p.isAdminRejected())
                .adminRejectionNote(p.getAdminRejectionNote())
                .amenities(p.getAmenities().stream().map(Amenity::getName).sorted().collect(Collectors.toList()))
                .amenityIds(p.getAmenities().stream().map(Amenity::getId).toList())
                .images(imageDtos)
                .videos(includeDetails ? p.getVideos().stream().map(v -> PropertyResponse.VideoDto.builder()
                        .id(v.getId()).videoUrl(v.getVideoUrl()).build()).collect(Collectors.toList()) : List.of())
                .tours360(tourDtos)
                .rooms(roomDtos)
                .totalRoomCount(totalRooms)
                .availableRoomCount(availableRooms)
                .nearestCollegeKm(nearestKm)
                .nearestCollegeName(nearestName)
                .viewCount(viewCount)
                .createdAt(p.getCreatedAt())
                .build();
    }

    private static int intOrZero(Integer value) {
        return value != null ? value : 0;
    }

    private static String resolveListingStatus(int availableRooms, int totalRooms) {
        if (availableRooms <= 0) return "FULLY_BOOKED";
        if (availableRooms < totalRooms) return "FEW_LEFT";
        return "AVAILABLE";
    }
}
