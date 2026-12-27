package com.rentHub.property.entity;

import com.rentHub.auth.entity.User;
import com.rentHub.shared.jpa.PostgresEnum;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "properties")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Property {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "landlord_id", nullable = false)
    private User landlord;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "property_type", nullable = false, columnDefinition = "property_type")
    private PropertyType propertyType;

    @Column(name = "rent_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal rentAmount;

    @Column(name = "security_deposit", precision = 10, scale = 2)
    private BigDecimal securityDeposit;

    private String city;
    private String area;

    @Column(name = "full_address", columnDefinition = "TEXT")
    private String fullAddress;

    private BigDecimal latitude;
    private BigDecimal longitude;

    @Column(name = "total_rooms")
    @Builder.Default
    private Integer totalRooms = 0;

    @Column(name = "available_rooms")
    @Builder.Default
    private Integer availableRooms = 0;

    /** Bedrooms in the whole unit; independent of how many rooms are rented out separately. */
    private Integer bedrooms;

    @Column(name = "bathroom_count")
    private Integer bathroomCount;

    @Column(name = "area_sq_ft")
    private Integer areaSqFt;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "furnishing_status", columnDefinition = "furnishing_status")
    private FurnishingStatus furnishingStatus;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "availability_status", columnDefinition = "availability_status")
    @Builder.Default
    private AvailabilityStatus availabilityStatus = AvailabilityStatus.AVAILABLE;

    @Enumerated(EnumType.STRING)
    @PostgresEnum
    @Column(name = "gender_preference", columnDefinition = "gender_preference")
    @Builder.Default
    private GenderPreference genderPreference = GenderPreference.ANY;

    @Column(columnDefinition = "TEXT")
    private String rules;

    @Column(name = "is_active")
    @Builder.Default
    private boolean active = true;

    /** Removed by the landlord. Kept in the database because bookings and payments refer to it. */
    @Column(name = "is_deleted")
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "admin_rejected")
    @Builder.Default
    private boolean adminRejected = false;

    @Column(name = "admin_rejection_note", columnDefinition = "TEXT")
    private String adminRejectionNote;

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("cover DESC, uploadedAt ASC")
    @Builder.Default
    private List<PropertyImage> images = new ArrayList<>();

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<PropertyVideo> videos = new ArrayList<>();

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<PropertyTour360> tours360 = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "property_amenity_mapping",
            joinColumns = @JoinColumn(name = "property_id"),
            inverseJoinColumns = @JoinColumn(name = "amenity_id")
    )
    @Builder.Default
    private Set<Amenity> amenities = new HashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum PropertyType {
        ROOM, HOSTEL, APARTMENT, FLAT, HOUSE
    }

    public enum FurnishingStatus {
        FURNISHED, SEMI_FURNISHED, UNFURNISHED
    }

    public enum AvailabilityStatus {
        AVAILABLE, OCCUPIED, RESERVED
    }

    public enum GenderPreference {
        MALE, FEMALE, ANY
    }
}
