package com.rentHub.visit.controller;

import com.rentHub.shared.dto.ApiResponse;
import com.rentHub.visit.dto.VisitRequest;
import com.rentHub.visit.dto.VisitResponse;
import com.rentHub.visit.dto.VisitUpdateRequest;
import com.rentHub.visit.service.VisitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/visits")
@RequiredArgsConstructor
public class VisitController {

    private final VisitService visitService;

    @PreAuthorize("hasRole('STUDENT')")
    @PostMapping
    public ResponseEntity<ApiResponse<VisitResponse>> request(
            @Valid @RequestBody VisitRequest request, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Visit requested",
                visitService.request(request, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<VisitResponse>>> getMine(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(visitService.getForStudent(userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @GetMapping("/landlord")
    public ResponseEntity<ApiResponse<List<VisitResponse>>> getForLandlord(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(visitService.getForLandlord(userDetails.getUsername())));
    }

    @PreAuthorize("hasAnyRole('STUDENT', 'LANDLORD')")
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<VisitResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody VisitUpdateRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Visit updated",
                visitService.update(id, request, userDetails.getUsername())));
    }
}
