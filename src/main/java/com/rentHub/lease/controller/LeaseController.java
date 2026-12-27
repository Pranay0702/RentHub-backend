package com.rentHub.lease.controller;

import com.rentHub.lease.dto.LeaseAgreementResponse;
import com.rentHub.lease.service.LeaseService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/leases")
@RequiredArgsConstructor
public class LeaseController {

    private final LeaseService leaseService;

    @PostMapping("/booking/{bookingId}/generate")
    public ResponseEntity<ApiResponse<LeaseAgreementResponse>> generate(
            @PathVariable UUID bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                leaseService.generate(bookingId, userDetails.getUsername())));
    }

    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<ApiResponse<LeaseAgreementResponse>> get(
            @PathVariable UUID bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                leaseService.getByBooking(bookingId, userDetails.getUsername())));
    }

    @PatchMapping("/booking/{bookingId}/sign")
    public ResponseEntity<ApiResponse<LeaseAgreementResponse>> sign(
            @PathVariable UUID bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                leaseService.sign(bookingId, userDetails.getUsername())));
    }

    @GetMapping("/booking/{bookingId}/pdf")
    public ResponseEntity<byte[]> pdf(
            @PathVariable UUID bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"lease-" + bookingId + ".pdf\"")
                .cacheControl(CacheControl.noStore())
                .body(leaseService.getPdf(bookingId, userDetails.getUsername()));
    }
}
