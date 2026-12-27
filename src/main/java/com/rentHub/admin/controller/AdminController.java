package com.rentHub.admin.controller;

import com.rentHub.admin.dto.AdminStatsResponse;
import com.rentHub.admin.dto.AdminUserResponse;
import com.rentHub.admin.dto.AdminVerificationRequestResponse;
import com.rentHub.admin.service.AdminService;
import com.rentHub.auth.service.VerificationService;
import com.rentHub.booking.dto.BookingResponse;
import com.rentHub.booking.service.BookingService;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.report.dto.ReportResponse;
import com.rentHub.report.service.ReportService;
import com.rentHub.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final ReportService reportService;
    private final BookingService bookingService;
    private final VerificationService verificationService;

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AdminStatsResponse>> stats() {
        return ResponseEntity.ok(ApiResponse.success(adminService.getStats()));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<Page<AdminUserResponse>>> users(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(adminService.getAllUsers(page, size)));
    }

    @GetMapping("/users/role/{role}")
    public ResponseEntity<ApiResponse<List<AdminUserResponse>>> usersByRole(@PathVariable String role) {
        return ResponseEntity.ok(ApiResponse.success(adminService.getUsersByRole(role)));
    }

    @GetMapping("/verification-requests")
    public ResponseEntity<ApiResponse<List<AdminVerificationRequestResponse>>> verificationRequests() {
        return ResponseEntity.ok(ApiResponse.success(adminService.getPendingVerificationRequests()));
    }

    /** Identity documents are private, so they are streamed here instead of being served as static files. */
    @GetMapping("/verification-requests/{id}/document")
    public ResponseEntity<Resource> verificationDocument(@PathVariable UUID id) {
        Resource document = verificationService.loadDocument(id);
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(document).orElse(MediaType.APPLICATION_OCTET_STREAM))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(document);
    }

    @PatchMapping("/users/{id}/verify")
    public ResponseEntity<ApiResponse<AdminUserResponse>> verifyUser(
            @PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("User verified",
                adminService.verifyUser(id, userDetails.getUsername())));
    }

    @PatchMapping("/users/{id}/reject")
    public ResponseEntity<ApiResponse<AdminUserResponse>> rejectVerification(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success("Verification rejected",
                adminService.rejectVerification(id, body != null ? body.get("note") : null, userDetails.getUsername())));
    }

    @PatchMapping("/users/{id}/toggle-active")
    public ResponseEntity<ApiResponse<AdminUserResponse>> toggleUser(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                adminService.toggleUserActive(id, userDetails.getUsername())));
    }

    @GetMapping("/properties")
    public ResponseEntity<ApiResponse<Page<PropertyResponse>>> properties(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(adminService.getAllProperties(page, size)));
    }

    @PatchMapping("/properties/{id}/reject")
    public ResponseEntity<ApiResponse<PropertyResponse>> rejectProperty(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.get("note") : null;
        return ResponseEntity.ok(ApiResponse.success(
                "Listing rejected",
                adminService.rejectProperty(id, note)));
    }

    @PatchMapping("/properties/{id}/restore")
    public ResponseEntity<ApiResponse<PropertyResponse>> restoreProperty(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Listing restored", adminService.restoreProperty(id)));
    }

    @GetMapping("/bookings")
    public ResponseEntity<ApiResponse<Page<BookingResponse>>> bookings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.getAllBookingsForAdmin(page, size)));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<List<ReportResponse>>> reports() {
        return ResponseEntity.ok(ApiResponse.success(reportService.getPendingReports()));
    }

    @PatchMapping("/reports/{id}")
    public ResponseEntity<ApiResponse<ReportResponse>> updateReport(
            @PathVariable UUID id, @RequestParam String status) {
        return ResponseEntity.ok(ApiResponse.success(reportService.updateStatus(id, status)));
    }
}
