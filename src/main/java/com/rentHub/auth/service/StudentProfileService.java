package com.rentHub.auth.service;

import com.rentHub.auth.dto.StudentProfileRequest;
import com.rentHub.auth.dto.StudentProfileResponse;
import com.rentHub.auth.entity.StudentProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentProfileService {

    private final StudentProfileRepository studentProfileRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public StudentProfileResponse getMyProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        StudentProfile profile = studentProfileRepository.findByUser_Id(user.getId())
                .orElse(StudentProfile.builder().user(user).build());
        return toResponse(profile);
    }

    @Transactional
    public StudentProfileResponse updateMyProfile(String email, StudentProfileRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        StudentProfile profile = studentProfileRepository.findByUser_Id(user.getId())
                .orElse(StudentProfile.builder().user(user).build());

        if (request.getCollegeName() != null) profile.setCollegeName(request.getCollegeName().trim());
        if (request.getCourse() != null) profile.setCourse(request.getCourse().trim());
        if (request.getPreferredLocation() != null) profile.setPreferredLocation(request.getPreferredLocation().trim());
        if (request.getBudgetMin() != null) profile.setBudgetMin(request.getBudgetMin());
        if (request.getBudgetMax() != null) profile.setBudgetMax(request.getBudgetMax());
        if (request.getLifestylePreferences() != null) profile.setLifestylePreferences(request.getLifestylePreferences().trim());

        return toResponse(studentProfileRepository.save(profile));
    }

    private StudentProfileResponse toResponse(StudentProfile p) {
        return StudentProfileResponse.builder()
                .id(p.getId())
                .userId(p.getUser() != null ? p.getUser().getId() : null)
                .collegeName(p.getCollegeName())
                .course(p.getCourse())
                .preferredLocation(p.getPreferredLocation())
                .budgetMin(p.getBudgetMin())
                .budgetMax(p.getBudgetMax())
                .lifestylePreferences(p.getLifestylePreferences())
                .build();
    }
}
