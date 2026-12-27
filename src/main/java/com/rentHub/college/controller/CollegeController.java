package com.rentHub.college.controller;

import com.rentHub.college.dto.CollegeDistanceResponse;
import com.rentHub.college.dto.CollegeResponse;
import com.rentHub.college.service.CollegeService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/colleges")
@RequiredArgsConstructor
public class CollegeController {

    private final CollegeService collegeService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CollegeResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.success(collegeService.all().stream().map(CollegeResponse::from).toList()));
    }

    @GetMapping("/property/{propertyId}/distances")
    public ResponseEntity<ApiResponse<List<CollegeDistanceResponse>>> distances(@PathVariable UUID propertyId) {
        return ResponseEntity.ok(ApiResponse.success(collegeService.distancesForProperty(propertyId)));
    }
}
