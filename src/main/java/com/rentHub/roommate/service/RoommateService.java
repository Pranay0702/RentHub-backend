package com.rentHub.roommate.service;

import com.rentHub.auth.entity.StudentProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.property.entity.Property.GenderPreference;
import com.rentHub.roommate.dto.RoommateProfileRequest;
import com.rentHub.roommate.dto.RoommateProfileResponse;
import com.rentHub.roommate.entity.RoommateProfile;
import com.rentHub.roommate.repository.RoommateProfileRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RoommateService {

    private static final Set<String> STOP_WORDS = Set.of(
            "and", "the", "with", "for", "who", "not", "but", "are", "have", "like", "prefer", "someone", "very");

    private final RoommateProfileRepository roommateProfileRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final UserRepository userRepository;

    @Transactional
    public RoommateProfileResponse upsert(RoommateProfileRequest request, String email) {
        if (request.getBudgetMin() != null && request.getBudgetMax() != null
                && request.getBudgetMin().compareTo(request.getBudgetMax()) > 0) {
            throw new BadRequestException("Minimum budget cannot be higher than the maximum");
        }
        User user = getUser(email);
        RoommateProfile profile = roommateProfileRepository.findByUser_Id(user.getId())
                .orElseGet(() -> RoommateProfile.builder().user(user).build());
        profile.setBudgetMin(request.getBudgetMin());
        profile.setBudgetMax(request.getBudgetMax());
        profile.setPreferredCity(request.getPreferredCity());
        profile.setGenderPreference(request.getGenderPreference() != null
                ? request.getGenderPreference() : GenderPreference.ANY);
        profile.setLifestyleNotes(request.getLifestyleNotes());
        profile.setActive(true);
        return toResponse(roommateProfileRepository.save(profile), null);
    }

    /** Hides the student from other people's matches. */
    @Transactional
    public void deactivate(String email) {
        roommateProfileRepository.findByUser_Id(getUser(email).getId()).ifPresent(p -> p.setActive(false));
    }

    @Transactional(readOnly = true)
    public RoommateProfileResponse getMyProfile(String email) {
        User user = getUser(email);
        return roommateProfileRepository.findByUser_Id(user.getId())
                .map(p -> toResponse(p, null))
                .orElseGet(() -> RoommateProfileResponse.builder()
                        .userId(user.getId()).fullName(user.getFullName()).build());
    }

    @Transactional(readOnly = true)
    public List<RoommateProfileResponse> findMatches(String email, String city) {
        User user = getUser(email);
        RoommateProfile mine = roommateProfileRepository.findByUser_Id(user.getId()).orElse(null);
        String myCollege = college(user);
        List<RoommateProfile> candidates = city != null && !city.isBlank()
                ? roommateProfileRepository.findByActiveTrueAndPreferredCityIgnoreCaseAndUser_IdNot(city, user.getId())
                : roommateProfileRepository.findByActiveTrueAndUser_IdNot(user.getId());
        return candidates.stream()
                .filter(p -> p.getUser().isActive() && p.getUser().getRole() == User.Role.STUDENT)
                .filter(p -> mine == null || genderCompatible(mine, p))
                .map(p -> toResponse(p, mine == null ? null : score(mine, myCollege, p)))
                .sorted(Comparator.comparing(RoommateProfileResponse::getMatchScore,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /** 0-100: budget overlap 40, same city 30, same college 15, shared lifestyle words 15. */
    int score(RoommateProfile mine, String myCollege, RoommateProfile other) {
        double score = 40 * budgetOverlap(mine, other);
        if (mine.getPreferredCity() != null && mine.getPreferredCity().equalsIgnoreCase(other.getPreferredCity())) {
            score += 30;
        }
        String theirCollege = college(other.getUser());
        if (myCollege != null && myCollege.equalsIgnoreCase(theirCollege)) {
            score += 15;
        }
        Set<String> shared = words(mine.getLifestyleNotes());
        shared.retainAll(words(other.getLifestyleNotes()));
        return (int) Math.round(score + Math.min(shared.size(), 3) * 5);
    }

    /**
     * Two people who asked for different genders cannot be matched. Gender itself is not collected,
     * so only the stated preferences are compared.
     */
    private static boolean genderCompatible(RoommateProfile a, RoommateProfile b) {
        GenderPreference x = a.getGenderPreference(), y = b.getGenderPreference();
        return x == null || y == null || x == GenderPreference.ANY || y == GenderPreference.ANY || x == y;
    }

    private static double budgetOverlap(RoommateProfile a, RoommateProfile b) {
        double aMin = value(a.getBudgetMin(), 0), aMax = value(a.getBudgetMax(), Double.MAX_VALUE);
        double bMin = value(b.getBudgetMin(), 0), bMax = value(b.getBudgetMax(), Double.MAX_VALUE);
        double shared = Math.min(aMax, bMax) - Math.max(aMin, bMin);
        if (shared < 0) return 0;
        double narrower = Math.min(aMax - aMin, bMax - bMin);
        return narrower <= 0 ? 1 : Math.min(shared / narrower, 1);
    }

    private static double value(BigDecimal amount, double fallback) {
        return amount != null ? amount.doubleValue() : fallback;
    }

    private static Set<String> words(String text) {
        if (text == null) return new HashSet<>();
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}]+"))
                .filter(w -> w.length() > 2 && !STOP_WORDS.contains(w))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private String college(User user) {
        return studentProfileRepository.findByUser_Id(user.getId())
                .map(StudentProfile::getCollegeName).filter(c -> !c.isBlank()).orElse(null);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private RoommateProfileResponse toResponse(RoommateProfile p, Integer score) {
        return RoommateProfileResponse.builder()
                .id(p.getId())
                .userId(p.getUser().getId())
                .fullName(p.getUser().getFullName())
                .profileImage(p.getUser().getProfileImage())
                .verified(p.getUser().isVerified())
                .collegeName(college(p.getUser()))
                .budgetMin(p.getBudgetMin())
                .budgetMax(p.getBudgetMax())
                .preferredCity(p.getPreferredCity())
                .genderPreference(p.getGenderPreference() != null ? p.getGenderPreference().name() : null)
                .lifestyleNotes(p.getLifestyleNotes())
                .active(p.isActive())
                .matchScore(score)
                .build();
    }
}
