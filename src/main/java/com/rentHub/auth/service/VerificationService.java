package com.rentHub.auth.service;

import com.rentHub.auth.dto.VerificationResponse;
import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.LandlordProfile.VerificationStatus;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.entity.VerificationRequest;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.auth.repository.VerificationRequestRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** Identity checks for landlords (citizenship, ownership papers) and students (student ID card). */
@Service
@RequiredArgsConstructor
public class VerificationService {

    private final VerificationRequestRepository verificationRequestRepository;
    private final UserRepository userRepository;
    private final LandlordProfileRepository landlordProfileRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    @Transactional
    public VerificationResponse submit(String email, String documentType, MultipartFile document) {
        User user = getUser(email);
        if (user.getRole() == User.Role.ADMIN) {
            throw new BadRequestException("Administrators do not need verification");
        }
        if (user.isVerified()) {
            throw new BadRequestException("Your account is already verified");
        }
        if (documentType == null || documentType.isBlank() || documentType.length() > 100) {
            throw new BadRequestException("Please choose a document type");
        }
        if (!verificationRequestRepository.findByUser_IdAndStatus(user.getId(), VerificationStatus.PENDING).isEmpty()) {
            throw new BadRequestException("Your documents are already being reviewed");
        }

        String documentKey = fileStorageService.storePrivateDocument(document);
        VerificationRequest saved = verificationRequestRepository.save(VerificationRequest.builder()
                .user(user)
                .documentType(documentType.trim())
                .documentUrl(documentKey)
                .status(VerificationStatus.PENDING)
                .build());

        landlordProfileRepository.findByUser_Id(user.getId()).ifPresent(profile -> {
            profile.setVerificationStatus(LandlordProfile.VerificationStatus.PENDING);
            profile.setVerificationDocument(documentKey);
            landlordProfileRepository.save(profile);
        });
        notificationService.notifyAdminsVerificationSubmitted(user);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public VerificationResponse getMyStatus(String email) {
        return getStatus(getUser(email));
    }

    public VerificationResponse getStatus(User user) {
        return verificationRequestRepository.findFirstByUser_IdOrderBySubmittedAtDesc(user.getId())
                .map(this::toResponse)
                .orElseGet(() -> VerificationResponse.builder()
                        .userId(user.getId())
                        .status(user.isVerified() ? "APPROVED" : "NOT_SUBMITTED")
                        .build());
    }

    /** Admin only: the controller route is restricted to ROLE_ADMIN. */
    @Transactional(readOnly = true)
    public Resource loadDocument(UUID requestId) {
        VerificationRequest request = verificationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification request not found"));
        return fileStorageService.loadPrivate(request.getDocumentUrl());
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private VerificationResponse toResponse(VerificationRequest r) {
        return VerificationResponse.builder()
                .id(r.getId())
                .userId(r.getUser().getId())
                .documentType(r.getDocumentType())
                .status(r.getStatus().name())
                .reviewNote(r.getReviewNote())
                .submittedAt(r.getSubmittedAt())
                .reviewedAt(r.getReviewedAt())
                .build();
    }
}
