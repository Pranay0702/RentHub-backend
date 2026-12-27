package com.rentHub.auth.controller;

import com.rentHub.auth.dto.StudentProfileRequest;
import com.rentHub.auth.dto.StudentProfileResponse;
import com.rentHub.auth.service.StudentProfileService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student/profile")
@RequiredArgsConstructor
public class StudentProfileController {

    private final StudentProfileService studentProfileService;

    @GetMapping
    public ResponseEntity<ApiResponse<StudentProfileResponse>> get(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                studentProfileService.getMyProfile(userDetails.getUsername())));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<StudentProfileResponse>> update(
            @Valid @RequestBody StudentProfileRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Profile updated",
                studentProfileService.updateMyProfile(userDetails.getUsername(), request)));
    }
}
