package com.rentHub.payment.controller;

import com.rentHub.payment.dto.EsewaVerifyRequest;
import com.rentHub.payment.dto.InitiatePaymentRequest;
import com.rentHub.payment.dto.KhaltiVerifyRequest;
import com.rentHub.payment.dto.PaymentMethodResponse;
import com.rentHub.payment.dto.PaymentInitiationResponse;
import com.rentHub.payment.dto.PaymentResponse;
import com.rentHub.payment.service.PaymentService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/methods")
    public ResponseEntity<ApiResponse<List<PaymentMethodResponse>>> methods() {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getMethods()));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping("/initiate")
    public ResponseEntity<ApiResponse<PaymentInitiationResponse>> initiate(
            @Valid @RequestBody InitiatePaymentRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.initiate(
                request.getBookingId(), request.getMonthNumber(), request.getPaymentMethod(),
                userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping("/esewa/verify")
    public ResponseEntity<ApiResponse<PaymentResponse>> verifyEsewa(
            @Valid @RequestBody EsewaVerifyRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.verifyEsewa(request.getData(), userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping("/khalti/verify")
    public ResponseEntity<ApiResponse<PaymentResponse>> verifyKhalti(
            @Valid @RequestBody KhaltiVerifyRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.verifyKhalti(request.getPidx(), userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping("/{id}/check")
    public ResponseEntity<ApiResponse<PaymentResponse>> recheck(
            @PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.recheck(id, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @PostMapping("/{id}/confirm-cash")
    public ResponseEntity<ApiResponse<PaymentResponse>> confirmCash(
            @PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Payment confirmed",
                paymentService.confirmCash(id, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> myPayments(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getMyPayments(userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @GetMapping("/landlord")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> landlordPayments(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.getLandlordPayments(userDetails.getUsername())));
    }
}
