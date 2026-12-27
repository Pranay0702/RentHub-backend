package com.rentHub.property.service;

import com.rentHub.analytics.repository.PropertyViewRepository;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.college.entity.College;
import com.rentHub.college.repository.CollegeRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.dto.AmenityResponse;
import com.rentHub.property.dto.PropertyRequest;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.entity.*;
import com.rentHub.property.repository.*;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.visit.service.VisitService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Creating, changing, showing and moderating listings. */
@Service
@RequiredArgsConstructor
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final AmenityRepository amenityRepository;
    private final UserRepository userRepository;
    private final PropertyViewRepository propertyViewRepository;
    private final CollegeRepository collegeRepository;
    private final PropertyRoomRepository propertyRoomRepository;
    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;
    private final PropertyMapper propertyMapper;
    private final VisitService visitService;

    @Cacheable(value = "amenities", sync = true)
    @Transactional(readOnly = true)
    public List<AmenityResponse> listAmenities() {
        return amenityRepository.findAllByOrderByNameAsc().stream().map(AmenityResponse::from).toList();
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
        return propertyMapper.toResponse(property, college, true);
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
        return propertyMapper.toPage(propertyRepository.findByDeletedFalse(PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by("createdAt").descending())), null);
    }

    @Transactional
    public PropertyResponse create(PropertyRequest request, String landlordEmail) {
        User landlord = userRepository.getByEmail(landlordEmail);

        Property property = mapRequest(new Property(), request);
        property.setLandlord(landlord);
        property.setAmenities(resolveAmenities(request.getAmenityIds()));
        Property saved = propertyRepository.save(property);
        return propertyMapper.toResponse(saved, null, false);
    }

    @Transactional
    public PropertyResponse update(UUID id, PropertyRequest request, String landlordEmail) {
        Property property = getOwned(id, landlordEmail);
        mapRequest(property, request);
        if (request.getAmenityIds() != null) {
            property.setAmenities(resolveAmenities(request.getAmenityIds()));
        }
        return propertyMapper.toResponse(propertyRepository.save(property), null, false);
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
        visitService.cancelAllFor(property);
    }

    @Transactional(readOnly = true)
    public List<PropertyResponse> getMyListings(String landlordEmail) {
        User landlord = userRepository.getByEmail(landlordEmail);
        return propertyMapper.toResponses(propertyRepository
                .findByLandlord_IdAndDeletedFalseOrderByCreatedAtDesc(landlord.getId()), null);
    }

    @Transactional
    public PropertyResponse rejectByAdmin(UUID propertyId, String note) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        property.setActive(false);
        property.setAdminRejected(true);
        property.setAdminRejectionNote(note != null && !note.isBlank() ? note.trim() : null);
        visitService.cancelAllFor(property);
        notificationService.notifyPropertyRejectedByAdmin(
                property.getLandlord(), property.getTitle(), note, property.getId());
        return propertyMapper.toResponse(propertyRepository.save(property), null, false);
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
        return propertyMapper.toResponse(propertyRepository.save(property), null, false);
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

    /** The listing, if it belongs to this landlord. */
    Property getOwned(UUID id, String email) {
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
}
