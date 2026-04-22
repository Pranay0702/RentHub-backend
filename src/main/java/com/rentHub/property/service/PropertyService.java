package com.rentHub.property.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.property.dto.PropertyRequest;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyImage;
import com.rentHub.property.repository.PropertyImageRepository;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import com.rentHub.shared.exception.UnauthorizedException;
import com.rentHub.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PropertyService {

    private static final Logger log = LoggerFactory.getLogger(PropertyService.class);

    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    // ---- Public: Search ----
    @Transactional(readOnly = true)
    public Page<PropertyResponse> searchProperties(
            String city, String type, BigDecimal minPrice,
            BigDecimal maxPrice, String keyword, int page, int size) {

        Property.PropertyType propertyType = null;
        if (type != null && !type.isBlank()) {
            try {
                propertyType = Property.PropertyType.valueOf(type.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid property type: " + type);
            }
            log.debug("Property search: city={}, type={}, minPrice={}, maxPrice={}, keyword={}",
                    city, type, minPrice, maxPrice, keyword);
        }

//        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Pageable pageable = PageRequest.of(page, size);
        return propertyRepository.searchProperties(
                        city,
                        propertyType != null ? propertyType.name() : null,  // ← was: type
                        minPrice, maxPrice, keyword, pageable)
                .map(this::toResponse);
    }

    // ---- Public: Get by ID ----
    @Transactional(readOnly = true)
    public PropertyResponse getById(Long id) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        return toResponse(property);
    }

    // ---- Landlord: Create ----
    @Transactional
    public PropertyResponse create(PropertyRequest request, String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Property property = Property.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .type(request.getType())
                .pricePerMonth(request.getPricePerMonth())
                .address(request.getAddress())
                .city(request.getCity())
                .district(request.getDistrict())
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .bedrooms(request.getBedrooms())
                .bathrooms(request.getBathrooms())
                .areaSqFt(request.getAreaSqFt())
                .amenities(request.getAmenities())
                .landlord(landlord)
                .build();
        log.info("Property created: id={}, landlord={}", property.getId(), landlordEmail);
        return toResponse(propertyRepository.save(property));
    }

    // ---- Landlord: Update ----
    @Transactional
    public PropertyResponse update(Long id, PropertyRequest request, String landlordEmail) {
        Property property = getPropertyOwnedBy(id, landlordEmail);

        property.setTitle(request.getTitle());
        property.setDescription(request.getDescription());
        property.setType(request.getType());
        property.setPricePerMonth(request.getPricePerMonth());
        property.setAddress(request.getAddress());
        property.setCity(request.getCity());
        property.setDistrict(request.getDistrict());
        property.setLatitude(request.getLatitude());
        property.setLongitude(request.getLongitude());
        property.setBedrooms(request.getBedrooms());
        property.setBathrooms(request.getBathrooms());
        property.setAreaSqFt(request.getAreaSqFt());
        property.setAmenities(request.getAmenities());
        log.info("Property updated: id={}, landlord={}", id, landlordEmail);

        return toResponse(propertyRepository.save(property));
    }

    // ---- Landlord: Delete ----
    @Transactional
    public void delete(Long id, String landlordEmail) {
        Property property = getPropertyOwnedBy(id, landlordEmail);
        property.setActive(false);
        propertyRepository.save(property);
        log.info("Property soft-deleted: id={}, landlord={}", id, landlordEmail);
    }

    // ---- Landlord: Upload images ----
    @Transactional
    public PropertyResponse uploadImages(Long propertyId, List<MultipartFile> files,
                                         boolean is360, String landlordEmail) {
        Property property = getPropertyOwnedBy(propertyId, landlordEmail);

        for (MultipartFile file : files) {
            String url = fileStorageService.storeFile(file, is360);
            boolean isPrimary = property.getImages().isEmpty();
            PropertyImage image = PropertyImage.builder()
                    .property(property)
                    .imageUrl(url)
                    .isPrimary(isPrimary)
                    .is360(is360)
                    .build();
            property.getImages().add(imageRepository.save(image));
        }

        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public void deleteImage(Long propertyId, Long imageId, String landlordEmail) {
        Property property = getPropertyOwnedBy(propertyId, landlordEmail);
        PropertyImage image = imageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));
        if (!image.getProperty().getId().equals(propertyId)) {
            throw new BadRequestException("Image does not belong to this property");
        }
        property.getImages().remove(image);
        imageRepository.delete(image);
    }

    // ---- Landlord: My listings ----
    @Transactional(readOnly = true)
    public List<PropertyResponse> getMyListings(String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return propertyRepository.findByLandlordIdAndActiveTrue(landlord.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    // ---- Helpers ----
    private Property getPropertyOwnedBy(Long id, String email) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        if (!property.getLandlord().getEmail().equals(email)) {
            log.warn("Unauthorized property access attempt: propertyId={}, requestedBy={}", id, email);
            throw new UnauthorizedException("You do not own this property");
        }
        return property;
    }

    private PropertyResponse toResponse(Property p) {
        List<String> amenityList = (p.getAmenities() != null && !p.getAmenities().isBlank())
                ? Arrays.asList(p.getAmenities().split(","))
                : Collections.emptyList();

        List<PropertyResponse.ImageDto> imageDtos = p.getImages().stream()
                .map(img -> PropertyResponse.ImageDto.builder()
                        .id(img.getId())
                        .imageUrl(img.getImageUrl())
                        .isPrimary(img.isPrimary())
                        .is360(img.is360())
                        .build())
                .collect(Collectors.toList());

        return PropertyResponse.builder()
                .id(p.getId())
                .title(p.getTitle())
                .description(p.getDescription())
                .type(p.getType().name())
                .pricePerMonth(p.getPricePerMonth())
                .address(p.getAddress())
                .city(p.getCity())
                .district(p.getDistrict())
                .latitude(p.getLatitude())
                .longitude(p.getLongitude())
                .bedrooms(p.getBedrooms())
                .bathrooms(p.getBathrooms())
                .areaSqFt(p.getAreaSqFt())
                .amenities(amenityList)
                .status(p.getStatus().name())
                .landlordId(p.getLandlord().getId())
                .landlordName(p.getLandlord().getFullName())
                .landlordPhone(p.getLandlord().getPhone())
                .images(imageDtos)
                .createdAt(p.getCreatedAt())
                .build();
    }
}
