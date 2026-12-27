package com.rentHub.booking.entity;

import com.rentHub.auth.entity.User;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyRoom;
import com.rentHub.shared.jpa.PostgresEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "bookings")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private PropertyRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "booking_status", columnDefinition = "booking_status")
    @Builder.Default
    private BookingStatus bookingStatus = BookingStatus.PENDING;

    @Column(name = "move_in_date")
    private LocalDate moveInDate;

    @Column(name = "lease_end_date")
    private LocalDate leaseEndDate;

    @Column(name = "duration_months")
    private Integer durationMonths;

    @Column(name = "booking_amount", precision = 10, scale = 2)
    private BigDecimal bookingAmount;

    @Column(columnDefinition = "TEXT")
    private String message;

    /** Rent due date the tenant was last reminded about. Written only by the reminder job. */
    @Column(name = "rent_reminded_for", updatable = false)
    private LocalDate rentRemindedFor;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum BookingStatus {
        PENDING, CONFIRMED, REJECTED, CANCELLED, COMPLETED
    }
}
