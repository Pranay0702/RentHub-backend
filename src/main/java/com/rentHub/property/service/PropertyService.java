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
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final PropertyImageRepository imageRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public Page<PropertyResponse> searchProperties(
            String city, String type, BigDecimal minPrice,
            BigDecimal maxPrice, String keyword, int page, int size) {

        Property.PropertyType typeEnum = null;
        if (type != null && !type.isBlank()) {
            try {
                typeEnum = Property.PropertyType.valueOf(type.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid property type: " + type);
            }
        }

        final String cityParam    = (city    != null && !city.isBlank())    ? city.trim()    : null;
        final String keywordParam = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        final Property.PropertyType finalType = typeEnum;

        Specification<Property> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            predicates.add(cb.equal(root.get("status"), Property.PropertyStatus.AVAILABLE));

            if (cityParam != null)
                predicates.add(cb.like(cb.lower(root.get("city")), "%" + cityParam.toLowerCase() + "%"));
            if (finalType != null)
                predicates.add(cb.equal(root.get("type"), finalType));
            if (minPrice != null)
                predicates.add(cb.greaterThanOrEqualTo(root.get("pricePerMonth"), minPrice));
            if (maxPrice != null)
                predicates.add(cb.lessThanOrEqualTo(root.get("pricePerMonth"), maxPrice));
            if (keywordParam != null) {
                String pattern = "%" + keywordParam.toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")),   pattern),
                    cb.like(cb.lower(root.get("address")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return propertyRepository.findAll(spec, pageable).map(this::toResponse);
    }

    public PropertyResponse getById(Long id) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        return toResponse(property);
    }

    @Transactional
    public PropertyResponse create(PropertyRequest request, String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Property property = Property.builder()
                .title(request.getTitle()).description(request.getDescription())
                .type(request.getType()).pricePerMonth(request.getPricePerMonth())
                .address(request.getAddress()).city(request.getCity())
                .district(request.getDistrict()).latitude(request.getLatitude())
                .longitude(request.getLongitude()).bedrooms(request.getBedrooms())
                .bathrooms(request.getBathrooms()).areaSqFt(request.getAreaSqFt())
                .amenities(request.getAmenities()).landlord(landlord).build();
        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public PropertyResponse update(Long id, PropertyRequest request, String landlordEmail) {
        Property property = getPropertyOwnedBy(id, landlordEmail);
        property.setTitle(request.getTitle()); property.setDescription(request.getDescription());
        property.setType(request.getType()); property.setPricePerMonth(request.getPricePerMonth());
        property.setAddress(request.getAddress()); property.setCity(request.getCity());
        property.setDistrict(request.getDistrict()); property.setLatitude(request.getLatitude());
        property.setLongitude(request.getLongitude()); property.setBedrooms(request.getBedrooms());
        property.setBathrooms(request.getBathrooms()); property.setAreaSqFt(request.getAreaSqFt());
        property.setAmenities(request.getAmenities());
        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public void delete(Long id, String landlordEmail) {
        Property property = getPropertyOwnedBy(id, landlordEmail);
        property.setActive(false);
        propertyRepository.save(property);
    }

    @Transactional
    public PropertyResponse uploadImages(Long propertyId, List<MultipartFile> files,
                                         boolean is360, String landlordEmail) {
        Property property = getPropertyOwnedBy(propertyId, landlordEmail);
        for (MultipartFile file : files) {
            String url = fileStorageService.storeFile(file);
            boolean isPrimary = property.getImages().isEmpty();
            PropertyImage image = PropertyImage.builder()
                    .property(property).imageUrl(url).isPrimary(isPrimary).is360(is360).build();
            property.getImages().add(imageRepository.save(image));
        }
        return toResponse(propertyRepository.save(property));
    }

    public List<PropertyResponse> getMyListings(String landlordEmail) {
        User landlord = userRepository.findByEmail(landlordEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return propertyRepository.findByLandlordIdAndActiveTrue(landlord.getId())
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    private Property getPropertyOwnedBy(Long id, String email) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        if (!property.getLandlord().getEmail().equals(email))
            throw new UnauthorizedException("You do not own this property");
        return property;
    }

    private PropertyResponse toResponse(Property p) {
        List<String> amenityList = (p.getAmenities() != null && !p.getAmenities().isBlank())
                ? Arrays.asList(p.getAmenities().split(",")) : Collections.emptyList();
        List<PropertyResponse.ImageDto> imageDtos = p.getImages().stream()
                .map(img -> PropertyResponse.ImageDto.builder()
                        .id(img.getId()).imageUrl(img.getImageUrl())
                        .isPrimary(img.isPrimary()).is360(img.is360()).build())
                .collect(Collectors.toList());
        return PropertyResponse.builder()
                .id(p.getId()).title(p.getTitle()).description(p.getDescription())
                .type(p.getType().name()).pricePerMonth(p.getPricePerMonth())
                .address(p.getAddress()).city(p.getCity()).district(p.getDistrict())
                .latitude(p.getLatitude()).longitude(p.getLongitude())
                .bedrooms(p.getBedrooms()).bathrooms(p.getBathrooms()).areaSqFt(p.getAreaSqFt())
                .amenities(amenityList).status(p.getStatus().name())
                .landlordId(p.getLandlord().getId()).landlordName(p.getLandlord().getFullName())
                .landlordPhone(p.getLandlord().getPhone()).images(imageDtos)
                .createdAt(p.getCreatedAt()).build();
    }
}
