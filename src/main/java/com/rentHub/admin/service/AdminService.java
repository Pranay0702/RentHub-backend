package com.rentHub.admin.service;

import com.rentHub.admin.dto.AdminStatsResponse;
import com.rentHub.admin.dto.AdminUserResponse;
import com.rentHub.admin.dto.AdminVerificationRequestResponse;
import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.LandlordProfile.VerificationStatus;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.entity.VerificationRequest;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.auth.repository.VerificationRequestRepository;
import com.rentHub.auth.service.VerificationService;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.service.PropertyService;
import com.rentHub.report.entity.Report;
import com.rentHub.report.repository.ReportRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final LandlordProfileRepository landlordProfileRepository;
    private final VerificationRequestRepository verificationRequestRepository;
    private final PropertyRepository propertyRepository;
    private final BookingRepository bookingRepository;
    private final ReportRepository reportRepository;
    private final NotificationService notificationService;
    private final PropertyService propertyService;
    private final VerificationService verificationService;

    @Transactional(readOnly = true)
    public AdminStatsResponse getStats() {
        return AdminStatsResponse.builder()
                .totalUsers(userRepository.count())
                .totalStudents(userRepository.countByRole(User.Role.STUDENT))
                .totalLandlords(userRepository.countByRole(User.Role.LANDLORD))
                .totalProperties(propertyRepository.countByDeletedFalse())
                .totalBookings(bookingRepository.count())
                .pendingVerifications(verificationRequestRepository.countByStatus(
                        LandlordProfile.VerificationStatus.PENDING))
                .pendingReports(reportRepository.countByStatus(Report.ReportStatus.PENDING))
                .build();
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> getAllUsers(int page, int size) {
        return userRepository.findAll(PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by("createdAt").descending()))
                .map(this::toAdminUser);
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> getUsersByRole(String role) {
        try {
            User.Role r = User.Role.valueOf(role.toUpperCase());
            return userRepository.findByRole(r).stream().map(this::toAdminUser).collect(Collectors.toList());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid role: " + role);
        }
    }

    @Transactional(readOnly = true)
    public List<AdminVerificationRequestResponse> getPendingVerificationRequests() {
        return verificationRequestRepository
                .findByStatusOrderBySubmittedAtDesc(LandlordProfile.VerificationStatus.PENDING)
                .stream()
                .map(this::toVerificationRequest)
                .collect(Collectors.toList());
    }

    @Transactional
    public AdminUserResponse verifyUser(UUID userId, String adminEmail) {
        return reviewVerification(userId, VerificationStatus.APPROVED, null, adminEmail);
    }

    @Transactional
    public AdminUserResponse rejectVerification(UUID userId, String note, String adminEmail) {
        return reviewVerification(userId, VerificationStatus.REJECTED, note, adminEmail);
    }

    private AdminUserResponse reviewVerification(UUID userId, VerificationStatus status, String note, String adminEmail) {
        User user = getUser(userId);
        if (user.getRole() == User.Role.ADMIN) {
            throw new BadRequestException("Administrators do not need verification");
        }
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin not found"));
        boolean approved = status == VerificationStatus.APPROVED;
        user.setVerified(approved);
        userRepository.save(user);
        landlordProfileRepository.findByUser_Id(userId).ifPresent(profile -> {
            profile.setVerificationStatus(status);
            landlordProfileRepository.save(profile);
        });
        verificationRequestRepository.findByUser_IdAndStatus(userId, VerificationStatus.PENDING).forEach(request -> {
            request.setStatus(status);
            request.setReviewedBy(admin);
            request.setReviewedAt(LocalDateTime.now());
            request.setReviewNote(note != null && !note.isBlank() ? note.trim() : null);
            verificationRequestRepository.save(request);
        });
        if (approved) {
            notificationService.notifyUserVerified(user);
        } else {
            notificationService.notifyVerificationRejected(user, note);
        }
        return toAdminUser(user);
    }

    @Transactional
    public AdminUserResponse toggleUserActive(UUID userId, String adminEmail) {
        User user = getUser(userId);
        if (user.getEmail().equals(adminEmail)) {
            throw new BadRequestException("You cannot suspend your own admin account");
        }
        user.setActive(!user.isActive());
        User saved = userRepository.save(user);
        notificationService.notifyAccountStatusChanged(saved, saved.isActive());
        return toAdminUser(saved);
    }

    @Transactional(readOnly = true)
    public Page<PropertyResponse> getAllProperties(int page, int size) {
        return propertyService.getAllForAdmin(page, size);
    }

    @Transactional
    public PropertyResponse rejectProperty(UUID propertyId, String note) {
        return propertyService.rejectByAdmin(propertyId, note);
    }

    @Transactional
    public PropertyResponse restoreProperty(UUID propertyId) {
        return propertyService.restoreByAdmin(propertyId);
    }

    private User getUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private AdminUserResponse toAdminUser(User u) {
        String verifStatus = u.getRole() == User.Role.ADMIN ? null : verificationService.getStatus(u).getStatus();
        return AdminUserResponse.builder()
                .id(u.getId())
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phone(u.getPhone())
                .role(u.getRole().name())
                .verified(u.isVerified())
                .active(u.isActive())
                .createdAt(u.getCreatedAt())
                .bookingCount(bookingRepository.countByStudent_Id(u.getId()))
                .verificationStatus(verifStatus)
                .build();
    }

    private AdminVerificationRequestResponse toVerificationRequest(VerificationRequest req) {
        User u = req.getUser();
        return AdminVerificationRequestResponse.builder()
                .requestId(req.getId())
                .userId(u.getId())
                .fullName(u.getFullName())
                .email(u.getEmail())
                .phone(u.getPhone())
                .documentType(req.getDocumentType())
                .role(u.getRole().name())
                .documentUrl("/admin/verification-requests/" + req.getId() + "/document")
                .status(req.getStatus().name())
                .submittedAt(req.getSubmittedAt())
                .build();
    }
}
