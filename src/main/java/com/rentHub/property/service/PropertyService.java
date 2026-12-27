package com.rentHub.property.service;

import com.rentHub.analytics.repository.PropertyViewRepository;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.college.entity.College;
import com.rentHub.college.repository.CollegeRepository;
import com.rentHub.property.dto.PropertyRequest;
import com.rentHub.property.dto.AmenityResponse;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.dto.PropertySearchCriteria;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.dto.PropertyRoomResponse;
import com.rentHub.property.entity.*;
import com.rentHub.property.repository.*;
import com.rentHub.property.spec.PropertySpecification;
import com.rentHub.recommendation.entity.SearchHistory;
import com.rentHub.recommendation.repository.SearchHistoryRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.FileStorageService;
import com.rentHub.shared.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;
    private final PropertyVideoRepository videoRepository;
    private final PropertyTour360Repository tour360Repository;
    private final AmenityRepository amenityRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final PropertyViewRepository propertyViewRepository;
    private final CollegeRepository collegeRepository;
    private final SearchHistoryRepository searchHistoryRepository;
    private final PropertyRoomRepository propertyRoomRepository;
    private final PropertyRoomService propertyRoomService;
    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;

    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_IMAGES = 20;
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "rentAmount", "rentAmount",
            "pricePerMonth", "rentAmount",
            "bedrooms", "bedrooms",
            "areaSqFt", "areaSqFt",
            "title", "title");

    @Value("${app.search.default-college-radius-km:25}")
    private double defaultCollegeRadiusKm;

    // Not read-only: a student's filters are saved to search_history, which drives recommendations
    @Transactional
    public Page<PropertyResponse> searchProperties(PropertySearchCriteria criteria, String userEmail) {
        Specification<Property> spec = Specification.where(PropertySpecification.activeAvailable())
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
                        criteria.getNorth(), criteria.getEast()));

        int page = Math.max(criteria.getPage(), 0);
        int size = Math.clamp(criteria.getSize(), 1, MAX_PAGE_SIZE);
        Sort sort = parseSort(criteria.getSort());
        Pageable pageable = PageRequest.of(page, size, sort);
        if (page == 0) {
            recordSearch(criteria, userEmail);
        }

        if (criteria.getCollegeId() != null) {
            College college = collegeRepository.findById(criteria.getCollegeId())
                    .orElseThrow(() -> new ResourceNotFoundException("College not found"));
            double radiusKm = criteria.getMaxDistanceKm() != null && criteria.getMaxDistanceKm() > 0
                    ? criteria.getMaxDistanceKm()
                    : defaultCollegeRadiusKm;
            List<Property> withinRadius = propertyRepository.findAll(spec, sort).stream()
                    .filter(p -> withinCollegeRadius(p, college, radiusKm))
                    .toList();
            int start = (int) Math.min(pageable.getOffset(), withinRadius.size());
            int end = Math.min(start + size, withinRadius.size());
            List<PropertyResponse> pageContent = withinRadius.subList(start, end).stream()
                    .map(p -> toResponse(p, college, false))
                    .toList();
            return new PageImpl<>(pageContent, pageable, withinRadius.size());
        }

        return propertyRepository.findAll(spec, pageable)
                .map(p -> toResponse(p, null, false));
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

    @Transactional(readOnly = true)
    public List<AmenityResponse> listAmenities() {
        return amenityRepository.findAllByOrderByNameAsc().stream().map(AmenityResponse::from).toList();
    }

    private boolean withinCollegeRadius(Property property, College college, double radiusKm) {
        if (property.getLatitude() == null || property.getLongitude() == null) {
            return false;
        }
        return GeoUtils.distanceKm(
                property.getLatitude(), property.getLongitude(),
                college.getLatitude(), college.getLongitude()) <= radiusKm;
    }

    @Transactional
    public void recordView(UUID propertyId, String userEmail) {
        if (userEmail == null || userEmail.isBlank()) return;
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        User viewer = userRepository.findByEmail(userEmail).orElse(null);
        if (viewer == null) return;
        if (property.getLandlord().getId().equals(viewer.getId())) return;
        if (viewer.getRole() == User.Role.ADMIN) return;

        LocalDateTime since = LocalDateTime.now().minusHours(1);
        if (propertyViewRepository.existsByProperty_IdAndUser_IdAndViewedAtAfter(
                propertyId, viewer.getId(), since)) {
            return;
        }
        propertyViewRepository.save(com.rentHub.analytics.entity.PropertyView.builder()
                .property(property)
                .user(viewer)
                .build());
    }

    @Transactional(readOnly = true)
    public PropertyResponse getById(UUID id, UUID collegeId, String viewerEmail) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        User viewer = viewerEmail != null ? userRepository.findByEmail(viewerEmail).orElse(null) : null;
        if (!isVisibleTo(property, viewer)) {
            throw new ResourceNotFoundException("Property not found");
        }
        College college = collegeId != null
                ? collegeRepository.findById(collegeId).orElse(null)
                : null;
        PropertyResponse response = toResponse(property, college, true);
        if (viewer == null) {
            response.setLandlordPhone(null); // contact details are for signed-in users
        }
        return response;
    }

    /** Hidden listings stay visible to their owner, admins, and students who have booked them. */
    private boolean isVisibleTo(Property p, User viewer) {
        boolean isPublic = p.isActive() && !p.isDeleted() && !p.isAdminRejected() && p.getLandlord().isActive();
        return isPublic || (viewer != null && (viewer.getRole() == User.Role.ADMIN
                || p.getLandlord().getId().equals(viewer.getId())
                || bookingRepository.existsByStudent_IdAndProperty_Id(viewer.getId(), p.getId())));
    }

    @Transactional(readOnly = true)
    public Page<PropertyResponse> getAllForAdmin(int page, int size) {
        return propertyRepository.findByDeletedFalse(PageRequest.of(
                        Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by("createdAt").descending()))
                .map(p -> toResponse(p, null, false));
    }

    @Transactional
    public PropertyResponse create(PropertyRequest request, String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Property property = mapRequest(new Property(), request);
        property.setLandlord(landlord);
        property.setAmenities(resolveAmenities(request.getAmenityIds()));
        Property saved = propertyRepository.save(property);
        return toResponse(saved, null, false);
    }

    @Transactional
    public PropertyResponse update(UUID id, PropertyRequest request, String landlordEmail) {
        Property property = getOwned(id, landlordEmail);
        mapRequest(property, request);
        if (request.getAmenityIds() != null) {
            property.setAmenities(resolveAmenities(request.getAmenityIds()));
        }
        return toResponse(propertyRepository.save(property), null, false);
    }

    @Transactional
    public void delete(UUID id, String landlordEmail) {
        Property property = getOwned(id, landlordEmail);
        if (bookingRepository.existsByProperty_IdAndBookingStatusIn(id,
                List.of(Booking.BookingStatus.PENDING, Booking.BookingStatus.CONFIRMED))) {
            throw new BadRequestException(
                    "This listing has open booking requests or a current tenant. Resolve those first.");
        }
        property.setActive(false);
        property.setDeleted(true);
        propertyRepository.save(property);
    }

    @Transactional
    public PropertyResponse uploadImages(UUID propertyId, List<MultipartFile> files, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        if (property.getImages().size() + files.size() > MAX_IMAGES) {
            throw new BadRequestException("A listing can have at most " + MAX_IMAGES + " images");
        }
        for (MultipartFile file : files) {
            String url = fileStorageService.store(file, FileStorageService.Category.PROPERTIES);
            boolean cover = property.getImages().isEmpty();
            property.getImages().add(imageRepository.save(PropertyImage.builder()
                    .property(property)
                    .imageUrl(url)
                    .cover(cover)
                    .build()));
        }
        return toResponse(propertyRepository.save(property), null, false);
    }

    @Transactional
    public PropertyResponse uploadVideo(UUID propertyId, MultipartFile file, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        String url = fileStorageService.store(file, FileStorageService.Category.VIDEOS);
        property.getVideos().add(videoRepository.save(PropertyVideo.builder()
                .property(property)
                .videoUrl(url)
                .build()));
        return toResponse(propertyRepository.save(property), null, false);
    }

    @Transactional
    public PropertyResponse uploadTour360(UUID propertyId, MultipartFile file, String thumbnailUrl, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        String url = fileStorageService.store(file, FileStorageService.Category.TOURS_360);
        property.getTours360().add(tour360Repository.save(PropertyTour360.builder()
                .property(property)
                .tourUrl(url)
                .thumbnailUrl(thumbnailUrl)
                .build()));
        return toResponse(propertyRepository.save(property), null, false);
    }

    @Transactional
    public void deleteImage(UUID propertyId, UUID imageId, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        PropertyImage image = property.getImages().stream().filter(i -> i.getId().equals(imageId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
        property.getImages().remove(image); // orphanRemoval deletes the row
        if (image.isCover() && !property.getImages().isEmpty()) {
            property.getImages().get(0).setCover(true);
        }
        propertyRepository.saveAndFlush(property);
        fileStorageService.deleteFile(image.getImageUrl());
    }

    @Transactional
    public PropertyResponse setCoverImage(UUID propertyId, UUID imageId, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        if (property.getImages().stream().noneMatch(i -> i.getId().equals(imageId))) {
            throw new ResourceNotFoundException("Image not found");
        }
        property.getImages().forEach(i -> i.setCover(i.getId().equals(imageId)));
        return toResponse(propertyRepository.save(property), null, true);
    }

    @Transactional
    public void deleteTour360(UUID propertyId, UUID tourId, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        PropertyTour360 tour = property.getTours360().stream().filter(t -> t.getId().equals(tourId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("360 image not found"));
        property.getTours360().remove(tour);
        propertyRepository.saveAndFlush(property);
        fileStorageService.deleteFile(tour.getTourUrl());
    }

    @Transactional
    public void deleteVideo(UUID propertyId, UUID videoId, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        PropertyVideo video = property.getVideos().stream().filter(v -> v.getId().equals(videoId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));
        property.getVideos().remove(video);
        propertyRepository.saveAndFlush(property);
        fileStorageService.deleteFile(video.getVideoUrl());
    }

    @Transactional(readOnly = true)
    public List<PropertyResponse> getMyListings(String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return propertyRepository.findByLandlord_IdAndDeletedFalseOrderByCreatedAtDesc(landlord.getId())
                .stream()
                .map(p -> toResponse(p, null, false))
                .collect(Collectors.toList());
    }

    @Transactional
    public PropertyResponse rejectByAdmin(UUID propertyId, String note) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        property.setActive(false);
        property.setAdminRejected(true);
        property.setAdminRejectionNote(note != null && !note.isBlank() ? note.trim() : null);
        notificationService.notifyPropertyRejectedByAdmin(
                property.getLandlord(), property.getTitle(), note, property.getId());
        return toResponse(propertyRepository.save(property), null, false);
    }

    @Transactional
    public PropertyResponse restoreByAdmin(UUID propertyId) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        if (property.isDeleted()) {
            throw new BadRequestException("The landlord has deleted this listing");
        }
        property.setActive(true);
        property.setAdminRejected(false);
        property.setAdminRejectionNote(null);
        notificationService.notifyPropertyRestored(property.getLandlord(), property.getTitle(), property.getId());
        return toResponse(propertyRepository.save(property), null, false);
    }

    public PropertyResponse toResponse(Property p, College referenceCollege, boolean includeDetails) {
        List<PropertyResponse.ImageDto> imageDtos = p.getImages().stream()
                .map(img -> PropertyResponse.ImageDto.builder()
                        .id(img.getId())
                        .imageUrl(img.getImageUrl())
                        .cover(img.isCover())
                        .primary(img.isCover())
                        .is360(false)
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
                ref = collegeRepository.findAll().stream()
                        .min(Comparator.comparingDouble(c -> GeoUtils.distanceKm(
                                p.getLatitude(), p.getLongitude(), c.getLatitude(), c.getLongitude())))
                        .orElse(null);
            }
            if (ref != null) {
                nearestKm = GeoUtils.distanceKm(p.getLatitude(), p.getLongitude(), ref.getLatitude(), ref.getLongitude());
                nearestName = ref.getName();
            }
        }

        var propertyRooms = propertyRoomRepository.findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(p.getId());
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
                .type(p.getPropertyType() != null ? p.getPropertyType().name() : null)
                .rentAmount(p.getRentAmount())
                .pricePerMonth(p.getRentAmount())
                .securityDeposit(p.getSecurityDeposit())
                .city(p.getCity())
                .area(p.getArea())
                .fullAddress(p.getFullAddress())
                .address(p.getFullAddress())
                .district(p.getArea())
                .latitude(p.getLatitude())
                .longitude(p.getLongitude())
                .totalRooms(totalRooms)
                .availableRooms(availableRooms)
                .bathroomCount(p.getBathroomCount())
                .bathrooms(p.getBathroomCount())
                .areaSqFt(p.getAreaSqFt())
                .bedrooms(p.getBedrooms())
                .furnishingStatus(p.getFurnishingStatus() != null ? p.getFurnishingStatus().name() : null)
                .availabilityStatus(avail)
                .status(avail)
                .genderPreference(p.getGenderPreference() != null ? p.getGenderPreference().name() : null)
                .rules(p.getRules())
                .landlordId(p.getLandlord().getId())
                .landlordName(p.getLandlord().getFullName())
                .landlordImage(p.getLandlord().getProfileImage())
                .landlordPhone(p.getLandlord().getPhone())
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
                .viewCount(propertyViewRepository.countByProperty_Id(p.getId()))
                .createdAt(p.getCreatedAt())
                .build();
    }

    private Property mapRequest(Property property, PropertyRequest request) {
        property.setTitle(request.getTitle());
        property.setDescription(request.getDescription());
        property.setPropertyType(request.getPropertyType());
        property.setRentAmount(request.getRentAmount());
        property.setSecurityDeposit(request.getSecurityDeposit());
        property.setCity(request.getCity());
        property.setArea(request.getArea());
        property.setFullAddress(request.getFullAddress());
        property.setLatitude(request.getLatitude());
        property.setLongitude(request.getLongitude());
        property.setBedrooms(request.getBedrooms());
        // Room counts belong to PropertyRoomService once individual rooms exist; editing the
        // description of a listing must not make occupied rooms look available again.
        boolean hasRooms = property.getId() != null && !propertyRoomRepository
                .findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(property.getId()).isEmpty();
        if (!hasRooms) {
            int total = request.getTotalRooms() != null
                    ? request.getTotalRooms() : Math.max(intOrZero(property.getTotalRooms()), 1);
            property.setTotalRooms(total);
            property.setAvailableRooms(
                    property.getAvailabilityStatus() == Property.AvailabilityStatus.AVAILABLE ? total : 0);
        }
        property.setBathroomCount(request.getBathroomCount());
        property.setAreaSqFt(request.getAreaSqFt());
        property.setFurnishingStatus(request.getFurnishingStatus());
        property.setGenderPreference(request.getGenderPreference() != null
                ? request.getGenderPreference() : Property.GenderPreference.ANY);
        property.setRules(request.getRules());
        return property;
    }

    private Set<Amenity> resolveAmenities(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        return new HashSet<>(amenityRepository.findAllById(ids));
    }

    private Property getOwned(UUID id, String email) {
        Property property = propertyRepository.findById(id)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        if (!property.getLandlord().getEmail().equals(email)) {
            throw new UnauthorizedException("You do not own this property");
        }
        return property;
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
