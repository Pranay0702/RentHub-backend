package com.rentHub.auth.controller;

import jakarta.validation.Valid;
import com.rentHub.auth.dto.LandlordProfileResponse;
import com.rentHub.auth.dto.LandlordProfileUpdateRequest;
import com.rentHub.auth.service.LandlordProfileService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/landlord/profile")
@RequiredArgsConstructor
public class LandlordProfileController {

    private final LandlordProfileService landlordProfileService;

    @GetMapping
    public ResponseEntity<ApiResponse<LandlordProfileResponse>> get(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                landlordProfileService.getMyProfile(userDetails.getUsername())));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<LandlordProfileResponse>> update(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody LandlordProfileUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated",
                landlordProfileService.updateMyProfile(userDetails.getUsername(), request)));
    }
}
