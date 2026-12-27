package com.rentHub.property.controller;

import com.rentHub.property.dto.PropertyRequest;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.dto.PropertySearchCriteria;
import com.rentHub.property.service.PropertyMediaService;
import com.rentHub.property.service.PropertySearchService;
import com.rentHub.property.service.PropertyService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PropertyController {

    private final PropertyService propertyService;
    private final PropertySearchService searchService;
    private final PropertyMediaService mediaService;

    @GetMapping({"/api/properties", "/api/properties/search"})
    public ResponseEntity<ApiResponse<Page<PropertyResponse>>> searchProperties(
            @ParameterObject @ModelAttribute PropertySearchCriteria criteria,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(searchService.search(
                criteria, userDetails != null ? userDetails.getUsername() : null)));
    }

    @GetMapping("/api/properties/{id}")
    public ResponseEntity<ApiResponse<PropertyResponse>> getProperty(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID collegeId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(propertyService.getById(
                id, collegeId, userDetails != null ? userDetails.getUsername() : null)));
    }

    @PostMapping("/api/properties/{id}/view")
    public ResponseEntity<ApiResponse<Void>> recordPropertyView(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails != null) {
            propertyService.recordView(id, userDetails.getUsername());
        }
        return ResponseEntity.ok(ApiResponse.success("View recorded", null));
    }

    @GetMapping("/api/landlord/properties")
    public ResponseEntity<ApiResponse<List<PropertyResponse>>> getMyListings(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                propertyService.getMyListings(userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @PostMapping(value = {"/api/landlord/properties", "/api/properties"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<PropertyResponse>> createProperty(
            @Valid @RequestBody PropertyRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Property created successfully",
                        propertyService.create(request, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @PutMapping({"/api/landlord/properties/{id}", "/api/properties/{id}"})
    public ResponseEntity<ApiResponse<PropertyResponse>> updateProperty(
            @PathVariable UUID id,
            @Valid @RequestBody PropertyRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Property updated",
                propertyService.update(id, request, userDetails.getUsername())));
    }

    @PreAuthorize("hasRole('LANDLORD')")
    @DeleteMapping({"/api/landlord/properties/{id}", "/api/properties/{id}"})
    public ResponseEntity<ApiResponse<Void>> deleteProperty(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        propertyService.delete(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Property deleted", null));
    }

    @PostMapping(value = "/api/landlord/properties/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PropertyResponse>> uploadImages(
            @PathVariable UUID id,
            @RequestParam("files") List<MultipartFile> files,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Images uploaded",
                mediaService.uploadImages(id, files, userDetails.getUsername())));
    }

    @PostMapping(value = "/api/landlord/properties/{id}/videos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PropertyResponse>> uploadVideo(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Video uploaded",
                mediaService.uploadVideo(id, file, userDetails.getUsername())));
    }

    @PostMapping(value = "/api/landlord/properties/{id}/tours", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<PropertyResponse>> uploadTour(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("360 tour uploaded",
                mediaService.uploadTour360(id, file, userDetails.getUsername())));
    }

    @DeleteMapping("/api/landlord/properties/{id}/images/{imageId}")
    public ResponseEntity<ApiResponse<Void>> deleteImage(
            @PathVariable UUID id,
            @PathVariable UUID imageId,
            @AuthenticationPrincipal UserDetails userDetails) {
        mediaService.deleteImage(id, imageId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Image deleted", null));
    }

    @PatchMapping("/api/landlord/properties/{id}/images/{imageId}/cover")
    public ResponseEntity<ApiResponse<PropertyResponse>> setCoverImage(
            @PathVariable UUID id,
            @PathVariable UUID imageId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Cover image updated",
                mediaService.setCoverImage(id, imageId, userDetails.getUsername())));
    }

    @DeleteMapping("/api/landlord/properties/{id}/tours/{tourId}")
    public ResponseEntity<ApiResponse<Void>> deleteTour(
            @PathVariable UUID id,
            @PathVariable UUID tourId,
            @AuthenticationPrincipal UserDetails userDetails) {
        mediaService.deleteTour360(id, tourId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("360 image deleted", null));
    }

    @DeleteMapping("/api/landlord/properties/{id}/videos/{videoId}")
    public ResponseEntity<ApiResponse<Void>> deleteVideo(
            @PathVariable UUID id,
            @PathVariable UUID videoId,
            @AuthenticationPrincipal UserDetails userDetails) {
        mediaService.deleteVideo(id, videoId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Video deleted", null));
    }
}
