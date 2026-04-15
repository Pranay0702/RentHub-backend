package com.rentHub.favorite.controller;

import com.rentHub.favorite.service.FavoriteService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @PostMapping("/toggle/{propertyId}")
    public ResponseEntity<?> toggle(
            @PathVariable Long propertyId,
            @AuthenticationPrincipal UserDetails userDetails) {

        boolean isSaved = favoriteService.toggleFavorite(propertyId, userDetails.getUsername());
        String message = isSaved ? "Saved to favorites" : "Removed from favorites";
        return ResponseEntity.ok(ApiResponse.success(message, isSaved));
    }

    @GetMapping("/check/{propertyId}")
    public ResponseEntity<?> check(
            @PathVariable Long propertyId,
            @AuthenticationPrincipal UserDetails userDetails) {

        boolean isSaved = favoriteService.isFavorited(propertyId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("ok", isSaved));
    }

    @GetMapping
    public ResponseEntity<?> getMyFavorites(
            @AuthenticationPrincipal UserDetails userDetails) {

        var favorites = favoriteService.getMyFavorites(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("ok", favorites));
    }
}