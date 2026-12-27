package com.rentHub.auth.controller;

import com.rentHub.auth.dto.ChangePasswordRequest;
import com.rentHub.auth.dto.ProfileUpdateRequest;
import com.rentHub.auth.dto.UserProfileResponse;
import com.rentHub.auth.service.UserService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/api/users/{userId}/profile")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getUserProfile(
            @PathVariable UUID userId, @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(ApiResponse.success(userService.getProfile(userId, principal.getUsername())));
    }

    @GetMapping("/api/profile")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getMyProfile(
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(ApiResponse.success(userService.getMyProfile(principal.getUsername())));
    }

    @PutMapping("/api/profile")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateMyProfile(
            @AuthenticationPrincipal UserDetails principal, @Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated successfully",
                userService.updateProfile(principal.getUsername(), request)));
    }

    @PutMapping("/api/profile/password")
    public ResponseEntity<ApiResponse<Map<String, String>>> changePassword(
            @AuthenticationPrincipal UserDetails principal, @Valid @RequestBody ChangePasswordRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully",
                Map.of("token", userService.changePassword(principal.getUsername(), request))));
    }

    @PostMapping(value = "/api/profile/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadProfilePicture(
            @AuthenticationPrincipal UserDetails principal, @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.success("Profile picture updated",
                Map.of("profileImage", userService.updateProfileImage(principal.getUsername(), file))));
    }

    @PostMapping(value = "/api/profile/banner", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadBannerPicture(
            @AuthenticationPrincipal UserDetails principal, @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.success("Banner image updated",
                Map.of("bannerImage", userService.updateBannerImage(principal.getUsername(), file))));
    }
}
