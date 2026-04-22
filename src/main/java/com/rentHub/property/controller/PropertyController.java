package com.rentHub.property.controller;

import com.rentHub.property.dto.PropertyRequest;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.service.PropertyService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class PropertyController {

    private final PropertyService propertyService;

    // ========== PUBLIC ENDPOINTS ==========

    @GetMapping("/api/properties")
    public ResponseEntity<ApiResponse<Page<PropertyResponse>>> searchProperties(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        Page<PropertyResponse> results = propertyService.searchProperties(
                city, type, minPrice, maxPrice, keyword, page, size);
        return ResponseEntity.ok(ApiResponse.success(results));
    }

    @GetMapping("/api/properties/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> getProperty(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(propertyService.getById(id)));
    }

    // ========== LANDLORD ENDPOINTS ==========

    @GetMapping("/api/landlord/properties")
    public ResponseEntity<ApiResponse<List<PropertyResponse>>> getMyListings(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                propertyService.getMyListings(userDetails.getUsername())));
    }

    @PostMapping(value = "/api/landlord/properties",
        consumes = {MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ApiResponse<PropertyResponse>> createProperty(
            @Valid @ModelAttribute PropertyRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        PropertyResponse created = propertyService.create(request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Property created successfully", created));
    }

    @PutMapping(value = "/api/landlord/properties/{id}",
            consumes = {MediaType.MULTIPART_FORM_DATA_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ApiResponse<PropertyResponse>> updateProperty(
            @PathVariable Long id,
            @Valid @ModelAttribute PropertyRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Property updated",
                propertyService.update(id, request, userDetails.getUsername())));
    }

    @DeleteMapping("/api/landlord/properties/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProperty(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        propertyService.delete(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Property deleted", null));
    }

    @PostMapping(value = "/api/landlord/properties/{id}/images",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PropertyResponse>> uploadImages(
            @PathVariable Long id,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(defaultValue = "false") boolean is360,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Images uploaded",
                propertyService.uploadImages(id, files, is360, userDetails.getUsername())));
    }

    @DeleteMapping("/api/landlord/properties/{id}/images/{imageId}")
    public ResponseEntity<ApiResponse<Void>> deleteImage(
            @PathVariable Long id,
            @PathVariable Long imageId,
            @AuthenticationPrincipal UserDetails userDetails) {
        propertyService.deleteImage(id, imageId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Image deleted", null));
    }
}
