package com.rentHub.auth.controller;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.shared.dto.ApiResponse;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;

    /**
     * Public profile — safe fields only (no password/email exposed).
     * Used by the messaging 3-dots "View User Profile".
     */
    @GetMapping("/api/users/{userId}/profile")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUserProfile(
            @PathVariable Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Map<String, Object> profile = new java.util.HashMap<>();
        profile.put("id", user.getId());
        profile.put("fullName", user.getFullName());
        profile.put("role", user.getRole().name());
        profile.put("phone", user.getPhone() != null ? user.getPhone() : "");
        profile.put("verified", user.isVerified());
        profile.put("createdAt", user.getCreatedAt() != null ? user.getCreatedAt().toString() : "");
        profile.put("profileImage", user.getProfileImage());
        profile.put("bannerImage", user.getBannerImage());

        return ResponseEntity.ok(ApiResponse.success(profile));
    }

    /**
     * Update own profile — full name and phone.
     */
    @PutMapping("/api/profile")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateMyProfile(
            @AuthenticationPrincipal UserDetails principal,
            @RequestBody Map<String, String> body) {

        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String fullName = body.get("fullName");
        String phone    = body.get("phone");

        if (fullName != null && !fullName.isBlank()) user.setFullName(fullName.trim());
        if (phone    != null && !phone.isBlank())    user.setPhone(phone.trim());

        userRepository.save(user);

        Map<String, Object> updated = Map.of(
                "id",       user.getId(),
                "fullName", user.getFullName(),
                "email",    user.getEmail(),
                "phone",    user.getPhone() != null ? user.getPhone() : "",
                "role",     user.getRole().name()
        );
        return ResponseEntity.ok(ApiResponse.success("Profile updated successfully", updated));
    }

    /**
     * Change own password — verifies current password before updating.
     */
    @PutMapping("/api/profile/password")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal UserDetails principal,
            @RequestBody Map<String, String> body) {

        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String currentPassword = body.get("currentPassword");
        String newPassword     = body.get("newPassword");

        if (currentPassword == null || newPassword == null)
            throw new BadRequestException("Both current and new password are required");
        if (newPassword.length() < 6)
            throw new BadRequestException("New password must be at least 6 characters");
        if (!passwordEncoder.matches(currentPassword, user.getPassword()))
            throw new BadRequestException("Current password is incorrect");

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        return ResponseEntity.ok(ApiResponse.success("Password changed successfully", null));
    }

    /**
     * Upload / replace profile picture.
     */
    @PostMapping(value = "/api/profile/picture", consumes = "multipart/form-data")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadProfilePicture(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam("file") MultipartFile file) {

        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Delete old image if present
        if (user.getProfileImage() != null) fileStorageService.deleteFile(user.getProfileImage());

        String url = fileStorageService.storeFile(file, false);
        user.setProfileImage(url);
        userRepository.save(user);

        return ResponseEntity.ok(ApiResponse.success("Profile picture updated", Map.of("profileImage", url)));
    }

    /**
     * Upload / replace banner picture.
     */
    @PostMapping(value = "/api/profile/banner", consumes = "multipart/form-data")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadBannerPicture(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam("file") MultipartFile file) {

        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getBannerImage() != null) fileStorageService.deleteFile(user.getBannerImage());

        String url = fileStorageService.storeFile(file, false);
        user.setBannerImage(url);
        userRepository.save(user);

        return ResponseEntity.ok(ApiResponse.success("Banner image updated", Map.of("bannerImage", url)));
    }
}
