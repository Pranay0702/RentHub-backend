package com.rentHub.roommate.entity;

import com.rentHub.auth.entity.User;
import com.rentHub.property.entity.Property;
import com.rentHub.shared.jpa.PostgresEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "roommate_profiles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RoommateProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "budget_min", precision = 10, scale = 2)
    private BigDecimal budgetMin;

    @Column(name = "budget_max", precision = 10, scale = 2)
    private BigDecimal budgetMax;

    @Column(name = "preferred_city")
    private String preferredCity;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "gender_preference", columnDefinition = "gender_preference")
    @Builder.Default
    private Property.GenderPreference genderPreference = Property.GenderPreference.ANY;

    @Column(name = "lifestyle_notes", columnDefinition = "TEXT")
    private String lifestyleNotes;

    @Column(name = "is_active")
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
