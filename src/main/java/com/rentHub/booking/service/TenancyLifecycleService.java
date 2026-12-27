package com.rentHub.booking.service;

import com.rentHub.booking.entity.AvailabilitySlot;
import com.rentHub.booking.entity.AvailabilitySlot.SlotStatus;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.entity.Booking.BookingStatus;
import com.rentHub.booking.repository.AvailabilitySlotRepository;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.Property.AvailabilityStatus;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.service.PropertyRoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Keeps rooms, properties and the availability calendar in step with the state of a booking. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class TenancyLifecycleService {

    private static final List<BookingStatus> ACTIVE = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyRoomService propertyRoomService;
    private final AvailabilitySlotRepository slotRepository;

    /** The room (or the whole property when it has no separate rooms) is now let. */
    public void occupy(Booking booking) {
        if (booking.getRoom() != null) {
            propertyRoomService.occupyRoom(booking.getRoom().getId());
        } else {
            setAvailability(booking.getProperty(), AvailabilityStatus.OCCUPIED);
        }
    }

    /** The tenancy is over or was cancelled, so the space can be let again. */
    public void vacate(Booking booking) {
        if (booking.getRoom() != null) {
            propertyRoomService.releaseRoom(booking.getRoom().getId());
        } else {
            setAvailability(booking.getProperty(), AvailabilityStatus.AVAILABLE);
        }
        releaseMoveInDate(booking);
    }

    /** Shows the requested move-in date as reserved. A date the landlord blocked stays blocked. */
    public void reserveMoveInDate(Booking booking) {
        AvailabilitySlot slot = findSlot(booking.getProperty(), booking.getMoveInDate());
        if (slot.getStatus() == SlotStatus.AVAILABLE) {
            slot.setStatus(SlotStatus.RESERVED);
            slotRepository.save(slot);
        }
    }

    /** Frees the move-in date unless another open booking wants the same day. */
    public void releaseMoveInDate(Booking booking) {
        if (booking.getMoveInDate() == null) return;
        bookingRepository.flush();
        if (bookingRepository.existsByProperty_IdAndMoveInDateAndBookingStatusIn(
                booking.getProperty().getId(), booking.getMoveInDate(), ACTIVE)) {
            return;
        }
        AvailabilitySlot slot = findSlot(booking.getProperty(), booking.getMoveInDate());
        if (slot.getId() != null && slot.getStatus() == SlotStatus.RESERVED) {
            slot.setStatus(SlotStatus.AVAILABLE);
            slotRepository.save(slot);
        }
    }

    public AvailabilitySlot findSlot(Property property, LocalDate date) {
        return slotRepository.findByProperty_IdAndSlotDate(property.getId(), date)
                .orElseGet(() -> AvailabilitySlot.builder().property(property).slotDate(date).build());
    }

    private void setAvailability(Property property, AvailabilityStatus status) {
        property.setAvailabilityStatus(status);
        int total = property.getTotalRooms() != null ? property.getTotalRooms() : 0;
        property.setAvailableRooms(status == AvailabilityStatus.AVAILABLE ? total : 0);
        propertyRepository.save(property);
    }
}
