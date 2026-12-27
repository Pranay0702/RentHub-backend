package com.rentHub.roommate.controller;

import com.rentHub.roommate.dto.RoommateProfileRequest;
import com.rentHub.roommate.dto.RoommateProfileResponse;
import com.rentHub.roommate.service.RoommateService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@PreAuthorize("hasRole('STUDENT')")
@RequestMapping("/api/roommates")
@RequiredArgsConstructor
public class RoommateController {

    private final RoommateService roommateService;

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<RoommateProfileResponse>> myProfile(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                roommateService.getMyProfile(userDetails.getUsername())));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<RoommateProfileResponse>> upsert(
            @Valid @RequestBody RoommateProfileRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                roommateService.upsert(request, userDetails.getUsername())));
    }

    @GetMapping("/matches")
    public ResponseEntity<ApiResponse<List<RoommateProfileResponse>>> matches(
            @RequestParam(required = false) String city,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                roommateService.findMatches(userDetails.getUsername(), city)));
    }

    @DeleteMapping("/profile")
    public ResponseEntity<ApiResponse<Void>> hide(@AuthenticationPrincipal UserDetails userDetails) {
        roommateService.deactivate(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("You are no longer shown to other students", null));
    }
}
