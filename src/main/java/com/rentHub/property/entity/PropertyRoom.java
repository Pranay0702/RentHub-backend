package com.rentHub.property.entity;

import com.rentHub.shared.jpa.PostgresEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "property_rooms")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PropertyRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "property_id", nullable = false)
    private Property property;

    @Column(name = "room_label", nullable = false, length = 100)
    private String roomLabel;

    @Column(name = "room_number", length = 50)
    private String roomNumber;

    @Column(name = "floor_label", length = 50)
    private String floorLabel;

    @Column(name = "rent_amount", precision = 10, scale = 2)
    private BigDecimal rentAmount;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "availability_status", columnDefinition = "availability_status")
    @Builder.Default
    private Property.AvailabilityStatus availabilityStatus = Property.AvailabilityStatus.AVAILABLE;

    @Column(name = "is_active")
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
