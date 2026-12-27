package com.rentHub.property.service;

import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.property.dto.PropertyRoomRequest;
import com.rentHub.property.dto.PropertyRoomResponse;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyRoom;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.repository.PropertyRoomRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PropertyRoomService {

    private final PropertyRoomRepository roomRepository;
    private final PropertyRepository propertyRepository;
    private final BookingRepository bookingRepository;

    @Transactional(readOnly = true)
    public List<PropertyRoomResponse> listForProperty(UUID propertyId, boolean availableOnly) {
        if (!propertyRepository.existsById(propertyId)) {
            throw new ResourceNotFoundException("Property not found");
        }
        return roomRepository.findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(propertyId).stream()
                .filter(r -> !availableOnly || r.getAvailabilityStatus() == Property.AvailabilityStatus.AVAILABLE)
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PropertyRoomResponse> listForLandlord(UUID propertyId, String landlordEmail) {
        getOwned(propertyId, landlordEmail);
        return listForProperty(propertyId, false);
    }

    @Transactional
    public PropertyRoomResponse create(UUID propertyId, PropertyRoomRequest request, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        if (request.getRoomLabel() == null || request.getRoomLabel().isBlank()) {
            throw new BadRequestException("Room label is required");
        }
        if (roomRepository.existsByProperty_IdAndRoomLabelIgnoreCaseAndActiveTrue(propertyId, request.getRoomLabel().trim())) {
            throw new BadRequestException("A room with this label already exists");
        }
        if (bookingRepository.existsByProperty_IdAndRoomIsNullAndBookingStatusIn(propertyId,
                List.of(Booking.BookingStatus.PENDING, Booking.BookingStatus.CONFIRMED))) {
            throw new BadRequestException(
                    "This listing is booked as a whole. Resolve that booking before adding rooms.");
        }
        PropertyRoom room = PropertyRoom.builder()
                .property(property)
                .roomLabel(request.getRoomLabel().trim())
                .roomNumber(request.getRoomNumber())
                .floorLabel(request.getFloorLabel())
                .rentAmount(request.getRentAmount())
                .description(request.getDescription())
                .availabilityStatus(Property.AvailabilityStatus.AVAILABLE)
                .active(true)
                .build();
        PropertyRoom saved = roomRepository.save(room);
        syncPropertyAvailability(property);
        return toResponse(saved);
    }

    @Transactional
    public PropertyRoomResponse update(UUID propertyId, UUID roomId, PropertyRoomRequest request, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        PropertyRoom room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        if (!room.getProperty().getId().equals(property.getId())) {
            throw new BadRequestException("Room does not belong to this property");
        }
        if (request.getRoomLabel() != null && !request.getRoomLabel().isBlank()) {
            String label = request.getRoomLabel().trim();
            if (!label.equalsIgnoreCase(room.getRoomLabel())
                    && roomRepository.existsByProperty_IdAndRoomLabelIgnoreCaseAndActiveTrue(propertyId, label)) {
                throw new BadRequestException("A room with this label already exists");
            }
            room.setRoomLabel(label);
        }
        if (request.getRoomNumber() != null) room.setRoomNumber(request.getRoomNumber());
        if (request.getFloorLabel() != null) room.setFloorLabel(request.getFloorLabel());
        if (request.getRentAmount() != null) room.setRentAmount(request.getRentAmount());
        if (request.getDescription() != null) room.setDescription(request.getDescription());
        PropertyRoom saved = roomRepository.save(room);
        syncPropertyAvailability(property);
        return toResponse(saved);
    }

    @Transactional
    public void delete(UUID propertyId, UUID roomId, String landlordEmail) {
        Property property = getOwned(propertyId, landlordEmail);
        PropertyRoom room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        if (!room.getProperty().getId().equals(property.getId())) {
            throw new BadRequestException("Room does not belong to this property");
        }
        if (room.getAvailabilityStatus() == Property.AvailabilityStatus.OCCUPIED) {
            throw new BadRequestException("Cannot delete an occupied room");
        }
        if (bookingRepository.existsByRoom_IdAndBookingStatusIn(roomId,
                List.of(Booking.BookingStatus.PENDING, Booking.BookingStatus.CONFIRMED))) {
            throw new BadRequestException("Respond to the open booking requests for this room first");
        }
        room.setActive(false);
        roomRepository.save(room);
        syncPropertyAvailability(property);
    }

    @Transactional
    public void releaseRoom(UUID roomId) {
        roomRepository.findById(roomId).ifPresent(room -> {
            room.setAvailabilityStatus(Property.AvailabilityStatus.AVAILABLE);
            roomRepository.save(room);
            syncPropertyAvailability(room.getProperty());
        });
    }

    @Transactional
    public void occupyRoom(UUID roomId) {
        roomRepository.findById(roomId).ifPresent(room -> {
            room.setAvailabilityStatus(Property.AvailabilityStatus.OCCUPIED);
            roomRepository.save(room);
            syncPropertyAvailability(room.getProperty());
        });
    }

    public void syncPropertyAvailability(Property property) {
        long available = roomRepository.countByProperty_IdAndActiveTrueAndAvailabilityStatus(
                property.getId(), Property.AvailabilityStatus.AVAILABLE);
        long total = roomRepository.findByProperty_IdAndActiveTrueOrderByRoomLabelAsc(property.getId()).size();
        if (total == 0) {
            // The last room was removed: the listing is let as a whole again
            property.setTotalRooms(1);
            property.setAvailableRooms(property.getAvailabilityStatus() == Property.AvailabilityStatus.AVAILABLE ? 1 : 0);
            propertyRepository.save(property);
            return;
        }
        property.setTotalRooms((int) total);
        property.setAvailableRooms((int) available);
        property.setAvailabilityStatus(available > 0
                ? Property.AvailabilityStatus.AVAILABLE
                : Property.AvailabilityStatus.OCCUPIED);
        propertyRepository.save(property);
    }

    private Property getOwned(UUID propertyId, String landlordEmail) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        if (!property.getLandlord().getEmail().equals(landlordEmail)) {
            throw new UnauthorizedException("Not your property");
        }
        return property;
    }

    public PropertyRoomResponse toResponse(PropertyRoom r) {
        var baseRent = r.getProperty() != null ? r.getProperty().getRentAmount() : null;
        return PropertyRoomResponse.builder()
                .id(r.getId())
                .propertyId(r.getProperty().getId())
                .roomLabel(r.getRoomLabel())
                .roomNumber(r.getRoomNumber())
                .floorLabel(r.getFloorLabel())
                .rentAmount(r.getRentAmount())
                .effectiveRent(r.getRentAmount() != null ? r.getRentAmount() : baseRent)
                .description(r.getDescription())
                .availabilityStatus(r.getAvailabilityStatus() != null ? r.getAvailabilityStatus().name() : "AVAILABLE")
                .active(r.isActive())
                .build();
    }
}
