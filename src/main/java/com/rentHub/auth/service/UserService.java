package com.rentHub.auth.service;

import java.util.function.Function;
import java.util.function.BiConsumer;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import com.rentHub.auth.security.JwtService;
import com.rentHub.auth.dto.ChangePasswordRequest;
import com.rentHub.auth.dto.ProfileUpdateRequest;
import com.rentHub.auth.dto.UserProfileResponse;
import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.StudentProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final LandlordProfileRepository landlordProfileRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final TransactionTemplate transaction;

    /** Blank becomes null: the column is unique, so two users with "" would collide. */
    public static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        return phone.replaceAll("[\\s-]", "");
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getMyProfile(String email) {
        User user = getByEmail(email);
        return toResponse(user, user);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(UUID userId, String viewerEmail) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toResponse(user, getByEmail(viewerEmail));
    }

    @Transactional
    public UserProfileResponse updateProfile(String email, ProfileUpdateRequest request) {
        User user = getByEmail(email);
        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName().trim());
        }
        if (request.getPhone() != null) {
            String phone = normalizePhone(request.getPhone());
            if (phone != null && userRepository.existsByPhoneAndIdNot(phone, user.getId())) {
                throw new BadRequestException("Phone number already registered");
            }
            user.setPhone(phone);
        }
        if (request.getBio() != null) {
            user.setBio(request.getBio().isBlank() ? null : request.getBio().trim());
        }
        return toResponse(userRepository.save(user), user);
    }

    @Transactional
    public String changePassword(String email, ChangePasswordRequest request) {
        User user = getByEmail(email);
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        // The new password ends all other sessions, so this one needs a new token
        return jwtService.generateToken(userDetailsService.loadUserByUsername(email));
    }

    public String updateProfileImage(String email, MultipartFile file) {
        return replaceImage(email, file, User::getProfileImage, User::setProfileImage);
    }

    public String updateBannerImage(String email, MultipartFile file) {
        return replaceImage(email, file, User::getBannerImage, User::setBannerImage);
    }

    /** The photo is resized before the transaction starts, so a slow upload does not hold a database connection. */
    private String replaceImage(String email, MultipartFile file,
                                Function<User, String> current, BiConsumer<User, String> change) {
        String url = fileStorageService.store(file, FileStorageService.Category.PROFILES);
        String old = transaction.execute(status -> {
            User user = getByEmail(email);
            String previous = current.apply(user);
            change.accept(user, url);
            userRepository.save(user);
            return previous;
        });
        fileStorageService.deleteFile(old);
        return url;
    }

    private User getByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /** Landlords publish a contact number; a student's number is only for landlords they have a booking with. */
    private boolean canSeePhone(User user, User viewer) {
        return user.getId().equals(viewer.getId())
                || viewer.getRole() == User.Role.ADMIN
                || user.getRole() == User.Role.LANDLORD
                || bookingRepository.existsByStudent_IdAndProperty_Landlord_Id(user.getId(), viewer.getId());
    }

    private UserProfileResponse toResponse(User user, User viewer) {
        return UserProfileResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getId().equals(viewer.getId()) ? user.getEmail() : null)
                .phone(canSeePhone(user, viewer) ? user.getPhone() : null)
                .role(user.getRole().name())
                .bio(user.getBio())
                .university(user.getRole() == User.Role.STUDENT
                        ? studentProfileRepository.findByUser_Id(user.getId())
                                .map(StudentProfile::getCollegeName).orElse(null) : null)
                .businessName(user.getRole() == User.Role.LANDLORD
                        ? landlordProfileRepository.findByUser_Id(user.getId())
                                .map(LandlordProfile::getBusinessName).orElse(null) : null)
                .verified(user.isVerified())
                .profileImage(user.getProfileImage())
                .bannerImage(user.getBannerImage())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
