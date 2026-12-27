package com.rentHub.shared.config;

import com.rentHub.auth.entity.LandlordProfile;
import com.rentHub.auth.entity.StudentProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.LandlordProfileRepository;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.entity.Booking;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.property.entity.*;
import com.rentHub.property.repository.AmenityRepository;
import com.rentHub.property.repository.PropertyImageRepository;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.repository.PropertyRoomRepository;
import com.rentHub.review.entity.Review;
import com.rentHub.review.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataSeeder {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final LandlordProfileRepository landlordProfileRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;
    private final AmenityRepository amenityRepository;
    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;
    private final PropertyRoomRepository propertyRoomRepository;
    private final PasswordEncoder passwordEncoder;

    /** Demo users/properties are off by default — use UI + manual admin SQL instead. */
    @Bean
    @ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
    public CommandLineRunner seedData() {
        return args -> {
            if (userRepository.existsByEmailIgnoreCase("admin@renthub.com")) {
                log.info("Demo data already present, skipping seed");
                return;
            }
            log.info("Seeding RentHub demo data (app.seed.enabled=true)...");
            String pw = passwordEncoder.encode("password123");

            User admin = userRepository.save(User.builder()
                    .fullName("RentHub Admin").email("admin@renthub.com")
                    .passwordHash(pw).phone("9841005005").role(User.Role.ADMIN)
                    .verified(true).active(true).build());

            User student = userRepository.save(User.builder()
                    .fullName("Aarav Sharma").email("aarav.sharma@gmail.com")
                    .passwordHash(pw).phone("9841001001").role(User.Role.STUDENT)
                    .verified(true).active(true).build());

            studentProfileRepository.save(StudentProfile.builder()
                    .user(student)
                    .collegeName("Islington College")
                    .course("BSc (Hons) Computing")
                    .preferredLocation("Lalitpur")
                    .budgetMin(new BigDecimal("5000"))
                    .budgetMax(new BigDecimal("12000"))
                    .build());

            User landlord = userRepository.save(User.builder()
                    .fullName("Ram Karki").email("ram.karki@gmail.com")
                    .passwordHash(pw).phone("9841003003").role(User.Role.LANDLORD)
                    .verified(true).active(true).build());

            landlordProfileRepository.save(LandlordProfile.builder()
                    .user(landlord)
                    .businessName("Ram Properties")
                    .verificationStatus(LandlordProfile.VerificationStatus.APPROVED)
                    .build());

            List<Amenity> allAmenities = amenityRepository.findAll();
            Amenity wifi = findAmenity(allAmenities, "WiFi");
            Amenity water = findAmenity(allAmenities, "Water Supply");
            Amenity kitchen = findAmenity(allAmenities, "Kitchen");

            Property p1 = propertyRepository.save(Property.builder()
                    .title("Bright Single Room in Baneshwor")
                    .description("Well-lit room ideal for students. Fast WiFi and 24/7 water.")
                    .propertyType(Property.PropertyType.ROOM)
                    .rentAmount(new BigDecimal("6500"))
                    .city("Kathmandu").area("Baneshwor")
                    .fullAddress("Baneshwor Height, House No. 12")
                    .latitude(new BigDecimal("27.6915")).longitude(new BigDecimal("85.3420"))
                    .totalRooms(1).availableRooms(1).bedrooms(2).bathroomCount(1)
                    .furnishingStatus(Property.FurnishingStatus.SEMI_FURNISHED)
                    .landlord(landlord)
                    .amenities(new HashSet<>(List.of(wifi, water)))
                    .build());

            Property p2 = propertyRepository.save(Property.builder()
                    .title("2BHK Flat in Pulchowk")
                    .description("Spacious flat close to shops and public transport.")
                    .propertyType(Property.PropertyType.FLAT)
                    .rentAmount(new BigDecimal("16000"))
                    .city("Lalitpur").area("Pulchowk")
                    .fullAddress("Pulchowk Road, near Harihar Bhawan")
                    .latitude(new BigDecimal("27.6788")).longitude(new BigDecimal("85.3183"))
                    .totalRooms(2).availableRooms(2).bedrooms(2).bathroomCount(2)
                    .furnishingStatus(Property.FurnishingStatus.FURNISHED)
                    .landlord(landlord)
                    .amenities(new HashSet<>(List.of(wifi, water, kitchen)))
                    .build());

            seedImage(p1, "https://images.unsplash.com/photo-1586023492125-27b2c045efd7?w=800&q=80", true);
            seedImage(p1, "https://images.unsplash.com/photo-1540518614846-7eded433c457?w=800&q=80", false);
            seedImage(p2, "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?w=800&q=80", true);

            PropertyRoom roomA = propertyRoomRepository.save(PropertyRoom.builder()
                    .property(p1).roomLabel("Room A").roomNumber("101")
                    .rentAmount(new BigDecimal("6500"))
                    .availabilityStatus(Property.AvailabilityStatus.OCCUPIED).build());
            propertyRoomRepository.save(PropertyRoom.builder()
                    .property(p1).roomLabel("Room B").roomNumber("102")
                    .rentAmount(new BigDecimal("7000"))
                    .availabilityStatus(Property.AvailabilityStatus.AVAILABLE).build());

            PropertyRoom flatMaster = propertyRoomRepository.save(PropertyRoom.builder()
                    .property(p2).roomLabel("Master Bedroom").roomNumber("201")
                    .rentAmount(new BigDecimal("9000"))
                    .availabilityStatus(Property.AvailabilityStatus.AVAILABLE).build());
            propertyRoomRepository.save(PropertyRoom.builder()
                    .property(p2).roomLabel("Second Bedroom").roomNumber("202")
                    .rentAmount(new BigDecimal("7000"))
                    .availabilityStatus(Property.AvailabilityStatus.AVAILABLE).build());

            p1.setTotalRooms(2);
            p1.setAvailableRooms(1);
            p2.setTotalRooms(2);
            p2.setAvailableRooms(2);
            propertyRepository.save(p1);
            propertyRepository.save(p2);

            bookingRepository.save(Booking.builder()
                    .student(student)
                    .property(p1)
                    .room(roomA)
                    .moveInDate(LocalDate.now().plusMonths(1))
                    .leaseEndDate(LocalDate.now().plusMonths(13))
                    .durationMonths(12)
                    .bookingAmount(roomA.getRentAmount())
                    .message("Demo confirmed booking for reviews and payments.")
                    .bookingStatus(Booking.BookingStatus.CONFIRMED)
                    .build());

            bookingRepository.save(Booking.builder()
                    .student(student)
                    .property(p2)
                    .room(flatMaster)
                    .moveInDate(LocalDate.now().plusMonths(2))
                    .leaseEndDate(LocalDate.now().plusMonths(8))
                    .durationMonths(6)
                    .bookingAmount(flatMaster.getRentAmount())
                    .message("Interested in this flat.")
                    .bookingStatus(Booking.BookingStatus.PENDING)
                    .build());

            reviewRepository.save(Review.builder()
                    .property(p1)
                    .reviewer(student)
                    .rating(5)
                    .comment("Great room, landlord is responsive. Perfect for students.")
                    .build());

            log.info("Seed complete: users={}, properties={}", userRepository.count(), propertyRepository.count());
            log.info("Demo login: student aarav.sharma@gmail.com / landlord ram.karki@gmail.com / admin admin@renthub.com — password: password123");
        };
    }

    private Amenity findAmenity(List<Amenity> list, String name) {
        return list.stream().filter(a -> a.getName().equals(name)).findFirst().orElse(list.get(0));
    }

    private void seedImage(Property property, String url, boolean cover) {
        imageRepository.save(PropertyImage.builder()
                .property(property).imageUrl(url).cover(cover).build());
    }
}
