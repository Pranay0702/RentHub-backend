package com.rentHub.property.controller;

import com.rentHub.property.dto.PropertyRoomRequest;
import com.rentHub.property.dto.PropertyRoomResponse;
import com.rentHub.property.service.PropertyRoomService;
import com.rentHub.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class PropertyRoomController {

    private final PropertyRoomService propertyRoomService;

    @GetMapping("/api/properties/{propertyId}/rooms")
    public ResponseEntity<ApiResponse<List<PropertyRoomResponse>>> listPublic(
            @PathVariable UUID propertyId,
            @RequestParam(defaultValue = "false") boolean availableOnly) {
        return ResponseEntity.ok(ApiResponse.success(
                propertyRoomService.listForProperty(propertyId, availableOnly)));
    }

    @GetMapping("/api/landlord/properties/{propertyId}/rooms")
    public ResponseEntity<ApiResponse<List<PropertyRoomResponse>>> listLandlord(
            @PathVariable UUID propertyId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                propertyRoomService.listForLandlord(propertyId, userDetails.getUsername())));
    }

    @PostMapping("/api/landlord/properties/{propertyId}/rooms")
    public ResponseEntity<ApiResponse<PropertyRoomResponse>> create(
            @PathVariable UUID propertyId,
            @Valid @RequestBody PropertyRoomRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Room added",
                propertyRoomService.create(propertyId, request, userDetails.getUsername())));
    }

    @PutMapping("/api/landlord/properties/{propertyId}/rooms/{roomId}")
    public ResponseEntity<ApiResponse<PropertyRoomResponse>> update(
            @PathVariable UUID propertyId,
            @PathVariable UUID roomId,
            @Valid @RequestBody PropertyRoomRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Room updated",
                propertyRoomService.update(propertyId, roomId, request, userDetails.getUsername())));
    }

    @DeleteMapping("/api/landlord/properties/{propertyId}/rooms/{roomId}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID propertyId,
            @PathVariable UUID roomId,
            @AuthenticationPrincipal UserDetails userDetails) {
        propertyRoomService.delete(propertyId, roomId, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Room removed", null));
    }
}
