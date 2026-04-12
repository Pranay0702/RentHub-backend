package com.rentHub.shared.config;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyImage;
import com.rentHub.property.repository.PropertyImageRepository;
import com.rentHub.property.repository.PropertyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataSeeder {

    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    public CommandLineRunner seedData() {
        return args -> {
            // Only seed if database is empty
            if (userRepository.count() > 0) {
                log.info("Database already has data — skipping seed.");
                return;
            }

            log.info("Seeding database with sample data...");
            String pw = passwordEncoder.encode("password123");

            // ── Users ──
            User aarav = userRepository.save(User.builder()
                    .fullName("Aarav Sharma").email("aarav.sharma@gmail.com")
                    .password(pw).phone("9841001001").role(User.Role.STUDENT)
                    .verified(true).active(true).build());

            User sita = userRepository.save(User.builder()
                    .fullName("Sita Thapa").email("sita.thapa@gmail.com")
                    .password(pw).phone("9841002002").role(User.Role.STUDENT)
                    .verified(true).active(true).build());

            User ram = userRepository.save(User.builder()
                    .fullName("Ram Karki").email("ram.karki@gmail.com")
                    .password(pw).phone("9841003003").role(User.Role.LANDLORD)
                    .verified(true).active(true).build());

            User gita = userRepository.save(User.builder()
                    .fullName("Gita Shrestha").email("gita.shrestha@gmail.com")
                    .password(pw).phone("9841004004").role(User.Role.LANDLORD)
                    .verified(true).active(true).build());

            userRepository.save(User.builder()
                    .fullName("RentHub Admin").email("admin@renthub.com")
                    .password(pw).phone("9841005005").role(User.Role.ADMIN)
                    .verified(true).active(true).build());

            // ── Properties ──
            Property p1 = propertyRepository.save(Property.builder()
                    .title("Bright Single Room in Baneshwor")
                    .description("A well-lit single room on the 2nd floor of a quiet residential house in Baneshwor. Ideal for students studying at nearby colleges. 24/7 water supply, fast WiFi, and a dedicated study table are included.")
                    .type(Property.PropertyType.ROOM)
                    .pricePerMonth(new BigDecimal("6500"))
                    .address("Baneshwor Height, House No. 12, Ward 10")
                    .city("Kathmandu").district("Kathmandu")
                    .latitude(27.6915).longitude(85.3420)
                    .bedrooms(1).bathrooms(1).areaSqFt(220.0)
                    .amenities("WiFi,Water,Electricity,Attached Bathroom,Study Table")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(ram).build());

            Property p2 = propertyRepository.save(Property.builder()
                    .title("2BHK Flat near Pulchowk Campus")
                    .description("Spacious 2BHK flat just 5 minutes walk from Pulchowk Engineering College. The flat is fully tiled, has an equipped kitchen with gas, two attached bathrooms, and a covered parking spot. Perfect for two students sharing.")
                    .type(Property.PropertyType.FLAT)
                    .pricePerMonth(new BigDecimal("16000"))
                    .address("Pulchowk, Near Engineering College Gate, Ward 3")
                    .city("Lalitpur").district("Lalitpur")
                    .latitude(27.6788).longitude(85.3183)
                    .bedrooms(2).bathrooms(2).areaSqFt(520.0)
                    .amenities("WiFi,Water,Electricity,Kitchen,Parking,24hr Security")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(ram).build());

            Property p3 = propertyRepository.save(Property.builder()
                    .title("Affordable Hostel in Koteshwor")
                    .description("Affordable and comfortable hostel accommodation in the heart of Koteshwor. Three meals per day are included in the rent. The hostel has a common study room, laundry machines, and round-the-clock security.")
                    .type(Property.PropertyType.HOSTEL)
                    .pricePerMonth(new BigDecimal("5500"))
                    .address("Koteshwor Chowk, Block B, Room 204")
                    .city("Kathmandu").district("Kathmandu")
                    .latitude(27.6845).longitude(85.3490)
                    .bedrooms(1).bathrooms(1).areaSqFt(150.0)
                    .amenities("WiFi,Meals Included,Laundry,Common Lounge,Security,Study Room")
                    .status(Property.PropertyStatus.RENTED)
                    .landlord(ram).build());

            Property p4 = propertyRepository.save(Property.builder()
                    .title("Modern Studio Apartment in Thamel")
                    .description("Modern fully furnished studio apartment in the vibrant Thamel area. Comes with a double bed, wardrobe, study desk, and a small kitchenette. Air conditioning and fast-speed WiFi included. Building residents have access to a gym.")
                    .type(Property.PropertyType.APARTMENT)
                    .pricePerMonth(new BigDecimal("18000"))
                    .address("Thamel, Near Garden of Dreams, Ward 16")
                    .city("Kathmandu").district("Kathmandu")
                    .latitude(27.7154).longitude(85.3123)
                    .bedrooms(1).bathrooms(1).areaSqFt(380.0)
                    .amenities("WiFi,Water,Electricity,Furnished,Air Conditioning,Gym Access")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(gita).build());

            Property p5 = propertyRepository.save(Property.builder()
                    .title("Budget Room next to TU Campus")
                    .description("Budget-friendly single room located just outside the main gate of Tribhuvan University. Perfect for TU students who want to minimize commute time. Room is clean, well-ventilated, and has a dedicated study area.")
                    .type(Property.PropertyType.ROOM)
                    .pricePerMonth(new BigDecimal("4500"))
                    .address("Kirtipur, Near TU Main Gate, Ward 2")
                    .city("Kathmandu").district("Kathmandu")
                    .latitude(27.6766).longitude(85.2788)
                    .bedrooms(1).bathrooms(1).areaSqFt(190.0)
                    .amenities("WiFi,Water,Electricity,Study Table,Quiet Area")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(gita).build());

            Property p6 = propertyRepository.save(Property.builder()
                    .title("2BHK with Mountain View, Lakeside Pokhara")
                    .description("Beautiful 2BHK apartment on the 3rd floor with a stunning view of the Annapurna range. Located on Lakeside Road, very close to Pokhara University. Fully equipped kitchen, two bedrooms and two bathrooms.")
                    .type(Property.PropertyType.APARTMENT)
                    .pricePerMonth(new BigDecimal("14000"))
                    .address("Pokhara-6, Lakeside Road, Near Phewa Tal")
                    .city("Pokhara").district("Kaski")
                    .latitude(28.2096).longitude(83.9856)
                    .bedrooms(2).bathrooms(2).areaSqFt(450.0)
                    .amenities("WiFi,Water,Electricity,Kitchen,Mountain View,Parking")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(gita).build());

            Property p7 = propertyRepository.save(Property.builder()
                    .title("Cozy Room with Balcony, Old Baneshwor")
                    .description("A cozy single room with a private balcony overlooking a quiet lane. Located a short walk from Tri-Chandra Campus and Baneshwor bus stop. The room comes with a shared kitchen area, a fully attached bathroom, and reliable WiFi.")
                    .type(Property.PropertyType.ROOM)
                    .pricePerMonth(new BigDecimal("7500"))
                    .address("Old Baneshwor, Near Tri-Chandra Campus, Ward 9")
                    .city("Kathmandu").district("Kathmandu")
                    .latitude(27.6922).longitude(85.3412)
                    .bedrooms(1).bathrooms(1).areaSqFt(280.0)
                    .amenities("WiFi,Water,Kitchen,Attached Bathroom,Balcony")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(ram).build());

            Property p8 = propertyRepository.save(Property.builder()
                    .title("Heritage Flat in Old Bhaktapur")
                    .description("Unique heritage-style flat in the heart of old Bhaktapur city. Two rooms and a shared courtyard in a traditional Newari building. Ideal for students at Khwopa Engineering College.")
                    .type(Property.PropertyType.FLAT)
                    .pricePerMonth(new BigDecimal("9000"))
                    .address("Bhaktapur, Suryamadhi Tole, Ward 4")
                    .city("Bhaktapur").district("Bhaktapur")
                    .latitude(27.6710).longitude(85.4298)
                    .bedrooms(2).bathrooms(1).areaSqFt(350.0)
                    .amenities("WiFi,Water,Traditional Architecture,Courtyard,Study Room")
                    .status(Property.PropertyStatus.AVAILABLE)
                    .landlord(gita).build());

            // ── Property Images ──
            seedImages(p1, List.of(
                "https://images.unsplash.com/photo-1586023492125-27b2c045efd7?w=800&q=80",
                "https://images.unsplash.com/photo-1540518614846-7eded433c457?w=800&q=80"));
            seedImages(p2, List.of(
                "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?w=800&q=80",
                "https://images.unsplash.com/photo-1522708323590-d24dbb6b0267?w=800&q=80",
                "https://images.unsplash.com/photo-1484101403633-562f891dc89a?w=800&q=80"));
            seedImages(p3, List.of(
                "https://images.unsplash.com/photo-1555854877-bab0e564b8d5?w=800&q=80",
                "https://images.unsplash.com/photo-1631049307264-da0ec9d70304?w=800&q=80"));
            seedImages(p4, List.of(
                "https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?w=800&q=80",
                "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?w=800&q=80",
                "https://images.unsplash.com/photo-1600607687920-4e2a09cf159d?w=800&q=80"));
            seedImages(p5, List.of(
                "https://images.unsplash.com/photo-1558618666-fcd25c85cd64?w=800&q=80",
                "https://images.unsplash.com/photo-1484154218962-a197022b5858?w=800&q=80"));
            seedImages(p6, List.of(
                "https://images.unsplash.com/photo-1545324418-cc1a3fa10c00?w=800&q=80",
                "https://images.unsplash.com/photo-1600607687644-c7171b42498b?w=800&q=80",
                "https://images.unsplash.com/photo-1615873968403-89e068629265?w=800&q=80"));
            seedImages(p7, List.of(
                "https://images.unsplash.com/photo-1493809842364-78817add7ffb?w=800&q=80",
                "https://images.unsplash.com/photo-1507089947368-19c1da9775ae?w=800&q=80"));
            seedImages(p8, List.of(
                "https://images.unsplash.com/photo-1600566753086-00f18fb6b3ea?w=800&q=80",
                "https://images.unsplash.com/photo-1583608205776-bfd35f0d9f83?w=800&q=80"));

            log.info("Seed complete: {} users, {} properties.",
                    userRepository.count(), propertyRepository.count());
        };
    }

    private void seedImages(Property property, List<String> urls) {
        for (int i = 0; i < urls.size(); i++) {
            imageRepository.save(PropertyImage.builder()
                    .property(property)
                    .imageUrl(urls.get(i))
                    .isPrimary(i == 0)
                    .is360(false)
                    .build());
        }
    }
}
