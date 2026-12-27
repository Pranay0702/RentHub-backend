package com.rentHub.booking.controller;

import com.rentHub.booking.dto.TenancyNoticeRequest;
import com.rentHub.booking.dto.TenancyNoticeResponse;
import com.rentHub.booking.service.TenancyNoticeService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class TenancyNoticeController {

    private final TenancyNoticeService tenancyNoticeService;

    @PreAuthorize("hasRole('LANDLORD')")
    @PostMapping("/{bookingId}/tenancy-notice")
    public ResponseEntity<ApiResponse<TenancyNoticeResponse>> issue(
            @PathVariable UUID bookingId,
            @Valid @RequestBody TenancyNoticeRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Vacate notice sent",
                tenancyNoticeService.issueNotice(bookingId, request, userDetails.getUsername())));
    }

    @GetMapping("/{bookingId}/tenancy-notice")
    public ResponseEntity<ApiResponse<TenancyNoticeResponse>> get(
            @PathVariable UUID bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                tenancyNoticeService.getForBooking(bookingId, userDetails.getUsername())));
    }
}
