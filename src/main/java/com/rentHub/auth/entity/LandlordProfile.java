package com.rentHub.auth.entity;

import com.rentHub.shared.jpa.PostgresEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "landlord_profiles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LandlordProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "citizenship_number")
    private String citizenshipNumber;

    @Column(name = "business_name")
    private String businessName;

    private String address;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "verification_status", columnDefinition = "verification_status")
    @Builder.Default
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(name = "verification_document", columnDefinition = "TEXT")
    private String verificationDocument;

    @Column(precision = 3, scale = 2)
    @Builder.Default
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "total_properties")
    @Builder.Default
    private Integer totalProperties = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum VerificationStatus {
        PENDING, APPROVED, REJECTED
    }
}
