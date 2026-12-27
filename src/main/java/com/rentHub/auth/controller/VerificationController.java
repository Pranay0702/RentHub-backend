package com.rentHub.auth.controller;

import com.rentHub.auth.dto.VerificationResponse;
import com.rentHub.auth.service.VerificationService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/verification")
@RequiredArgsConstructor
public class VerificationController {

    private final VerificationService verificationService;

    @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<VerificationResponse>> submit(
            @RequestParam String documentType,
            @RequestParam("document") MultipartFile document,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Verification submitted",
                verificationService.submit(userDetails.getUsername(), documentType, document)));
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<VerificationResponse>> status(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                verificationService.getMyStatus(userDetails.getUsername())));
    }
}
