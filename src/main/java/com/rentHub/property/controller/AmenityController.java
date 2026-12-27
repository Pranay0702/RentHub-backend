package com.rentHub.property.controller;

import com.rentHub.property.dto.AmenityResponse;
import com.rentHub.property.service.PropertyService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/amenities")
@RequiredArgsConstructor
public class AmenityController {

    private final PropertyService propertyService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AmenityResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.success(propertyService.listAmenities()));
    }
}
