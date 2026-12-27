package com.rentHub.favorite.controller;

import com.rentHub.favorite.dto.FavoriteResponse;
import com.rentHub.favorite.service.FavoriteService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping({"/api/favorites", "/api/favourites"})
@PreAuthorize("hasRole('STUDENT')")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @PostMapping("/{propertyId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggle(
            @PathVariable UUID propertyId,
            @AuthenticationPrincipal UserDetails userDetails) {
        boolean saved = favoriteService.toggle(propertyId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success(Map.of("saved", saved)));
    }

    @GetMapping("/check/{propertyId}")
    public ResponseEntity<ApiResponse<Boolean>> check(
            @PathVariable UUID propertyId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                favoriteService.isFavorite(propertyId, userDetails.getUsername())));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<FavoriteResponse>>> list(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                favoriteService.getMyFavorites(userDetails.getUsername())));
    }

    @DeleteMapping("/{propertyId}")
    public ResponseEntity<ApiResponse<Void>> remove(
            @PathVariable UUID propertyId,
            @AuthenticationPrincipal UserDetails userDetails) {
        favoriteService.remove(propertyId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Removed from favourites", null));
    }

    /** Property ids only, so listing cards can show which hearts are filled with a single request. */
    @GetMapping("/ids")
    public ResponseEntity<ApiResponse<List<UUID>>> ids(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(favoriteService.getMyFavoriteIds(userDetails.getUsername())));
    }
}
