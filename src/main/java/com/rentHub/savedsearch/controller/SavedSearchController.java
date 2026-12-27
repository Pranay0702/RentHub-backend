package com.rentHub.savedsearch.controller;

import com.rentHub.savedsearch.dto.SavedSearchRequest;
import com.rentHub.savedsearch.dto.SavedSearchResponse;
import com.rentHub.savedsearch.dto.SavedSearchUpdateRequest;
import com.rentHub.savedsearch.service.SavedSearchService;
import com.rentHub.shared.dto.ApiResponse;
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
@RequestMapping("/api/saved-searches")
@PreAuthorize("hasRole('STUDENT')")
@RequiredArgsConstructor
public class SavedSearchController {

    private final SavedSearchService savedSearchService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SavedSearchResponse>>> getMine(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(savedSearchService.getMine(userDetails.getUsername())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SavedSearchResponse>> save(
            @Valid @RequestBody SavedSearchRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Search saved",
                savedSearchService.save(request, userDetails.getUsername())));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<SavedSearchResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody SavedSearchUpdateRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Search updated",
                savedSearchService.setEmailAlerts(id, request.getEmailAlerts(), userDetails.getUsername())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        savedSearchService.delete(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Search removed", null));
    }
}
