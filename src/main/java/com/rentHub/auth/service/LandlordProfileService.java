package com.rentHub.auth.service;

import com.rentHub.auth.dto.LandlordProfileResponse;
import com.rentHub.auth.dto.LandlordProfileUpdateRequest;
import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.review.repository.ReviewRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class LandlordProfileService {

    private final LandlordProfileRepository landlordProfileRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final ReviewRepository reviewRepository;
    private final VerificationService verificationService;

    @Transactional(readOnly = true)
    public LandlordProfileResponse getMyProfile(String email) {
        User user = getUser(email);
        return toResponse(landlordProfileRepository.findByUser_Id(user.getId())
                .orElseGet(() -> LandlordProfile.builder().user(user).build()), user);
    }

    @Transactional
    public LandlordProfileResponse updateMyProfile(String email, LandlordProfileUpdateRequest request) {
        User user = getUser(email);
        LandlordProfile profile = landlordProfileRepository.findByUser_Id(user.getId())
                .orElseGet(() -> LandlordProfile.builder().user(user).build());
        if (request.getBusinessName() != null) profile.setBusinessName(request.getBusinessName().trim());
        if (request.getAddress() != null) profile.setAddress(request.getAddress().trim());
        if (request.getCitizenshipNumber() != null) profile.setCitizenshipNumber(request.getCitizenshipNumber().trim());
        return toResponse(landlordProfileRepository.save(profile), user);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private LandlordProfileResponse toResponse(LandlordProfile profile, User user) {
        Double rating = reviewRepository.averageRatingByLandlordId(user.getId());
        return LandlordProfileResponse.builder()
                .id(profile.getId())
                .userId(user.getId())
                .citizenshipNumber(profile.getCitizenshipNumber())
                .businessName(profile.getBusinessName())
                .address(profile.getAddress())
                .verificationStatus(verificationService.getStatus(user).getStatus())
                .rating(rating != null
                        ? BigDecimal.valueOf(rating).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .totalProperties((int) propertyRepository.countByLandlord_IdAndDeletedFalse(user.getId()))
                .build();
    }
}
