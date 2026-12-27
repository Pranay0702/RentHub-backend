package com.rentHub.booking.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tenancy_notices")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TenancyNotice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @Column(name = "notice_message", nullable = false, columnDefinition = "TEXT")
    private String noticeMessage;

    @Column(name = "notice_days", nullable = false)
    private int noticeDays;

    @Column(name = "vacate_date", nullable = false)
    private LocalDate vacateDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private NoticeStatus status = NoticeStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum NoticeStatus {
        ACTIVE, COMPLETED, CANCELLED
    }
}
