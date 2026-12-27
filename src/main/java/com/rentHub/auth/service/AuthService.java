package com.rentHub.auth.service;

import com.rentHub.auth.dto.AuthResponse;
import com.rentHub.auth.dto.LoginRequest;
import com.rentHub.auth.dto.RegisterRequest;
import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.StudentProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.auth.security.JwtService;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final LandlordProfileRepository landlordProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final EmailService emailService;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.getRole() == User.Role.ADMIN) {
            throw new BadRequestException("Please register as a student or a landlord");
        }
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("Email already registered");
        }
        String phone = UserService.normalizePhone(request.getPhone());
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new BadRequestException("Phone number already registered");
        }

        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .phone(phone)
                .role(request.getRole() != null ? request.getRole() : User.Role.STUDENT)
                .build();
        userRepository.save(user);

        if (user.getRole() == User.Role.STUDENT) {
            studentProfileRepository.save(StudentProfile.builder()
                    .user(user)
                    .collegeName(request.getCollegeName())
                    .course(request.getCourse())
                    .preferredLocation(request.getPreferredLocation())
                    .budgetMin(request.getBudgetMin())
                    .budgetMax(request.getBudgetMax())
                    .build());
        } else if (user.getRole() == User.Role.LANDLORD) {
            landlordProfileRepository.save(LandlordProfile.builder()
                    .user(user)
                    .businessName(request.getBusinessName())
                    .citizenshipNumber(request.getCitizenshipNumber())
                    .build());
        }

        return buildAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim();
        // Throws BadCredentialsException or DisabledException, mapped by GlobalExceptionHandler
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("User not found"));
        return buildAuthResponse(user);
    }

    @Transactional
    public void forgotPassword(String email) {
        userRepository.findByEmail(email.trim()).filter(User::isActive).ifPresent(user -> {
            String token = UUID.randomUUID().toString();
            // Only the hash is stored, so a leaked database cannot be used to reset accounts
            user.setResetToken(sha256(token));
            user.setResetTokenExpiry(LocalDateTime.now().plusHours(1));
            userRepository.save(user);
            emailService.sendPasswordResetEmail(user.getEmail(), token, frontendUrl);
        });
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = userRepository.findByResetToken(sha256(token))
                .orElseThrow(() -> new BadRequestException("Invalid or expired reset token"));
        if (user.getResetTokenExpiry() == null || user.getResetTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Reset link has expired. Please request a new one.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        userRepository.save(user);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private AuthResponse buildAuthResponse(User user) {
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getEmail());
        String token = jwtService.generateToken(userDetails);
        return AuthResponse.builder()
                .token(token)
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .phone(user.getPhone())
                .profileImage(user.getProfileImage())
                .bannerImage(user.getBannerImage())
                .bio(user.getBio())
                .verified(user.isVerified())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
