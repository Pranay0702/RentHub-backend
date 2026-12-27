package com.rentHub.lease.entity;

import com.rentHub.booking.entity.Booking;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "lease_agreements")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LeaseAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @Column(name = "document_url", columnDefinition = "TEXT")
    private String documentUrl;

    @Column(columnDefinition = "TEXT")
    private String terms;

    @Column(name = "signed_by_student")
    @Builder.Default
    private boolean signedByStudent = false;

    @Column(name = "signed_by_landlord")
    @Builder.Default
    private boolean signedByLandlord = false;

    @Column(name = "student_signed_at")
    private LocalDateTime studentSignedAt;

    @Column(name = "landlord_signed_at")
    private LocalDateTime landlordSignedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
