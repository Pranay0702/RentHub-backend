package com.rentHub.booking.controller;

import com.rentHub.booking.dto.BookingRequest;
import com.rentHub.booking.dto.AvailabilitySlotResponse;
import com.rentHub.booking.dto.BookingResponse;
import com.rentHub.booking.service.BookingService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping
    public ResponseEntity<ApiResponse<BookingResponse>> create(
            @Valid @RequestBody BookingRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Booking request sent",
                        bookingService.createBooking(request, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getMyBookings(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                bookingService.getMyBookings(userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @RequestMapping(value = "/{id}/cancel", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<ApiResponse<BookingResponse>> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Booking cancelled",
                bookingService.cancelBooking(id, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<BookingResponse>> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return cancel(id, userDetails);
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @GetMapping("/landlord")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getLandlordBookings(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                bookingService.getBookingsForLandlord(userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @RequestMapping(value = "/{id}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<ApiResponse<BookingResponse>> updateStatus(
            @PathVariable UUID id,
            @RequestParam(required = false) String status,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        String requested = status != null ? status : body != null ? body.get("status") : null;
        return ResponseEntity.ok(ApiResponse.success("Status updated",
                bookingService.updateStatus(id, requested, userDetails.getUsername())));
    }

    @GetMapping("/properties/{propertyId}/availability")
    public ResponseEntity<ApiResponse<List<AvailabilitySlotResponse>>> availability(
            @PathVariable UUID propertyId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.getAvailability(propertyId, from, to)));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @PostMapping("/properties/{propertyId}/availability")
    public ResponseEntity<ApiResponse<Void>> setAvailability(
            @PathVariable UUID propertyId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam String status,
            @AuthenticationPrincipal UserDetails userDetails) {
        bookingService.setAvailability(propertyId, date, status, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Availability updated", null));
    }
}
