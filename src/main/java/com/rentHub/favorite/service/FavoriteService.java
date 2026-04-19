package com.rentHub.favorite.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.favorite.dto.FavoriteResponse;
import com.rentHub.favorite.entity.Favorite;
import com.rentHub.favorite.repository.FavoriteRepository;
import com.rentHub.property.entity.Property;
import com.rentHub.property.entity.PropertyImage;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;

    @Transactional
    public boolean toggleFavorite(Long propertyId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        var existing = favoriteRepository.findByUserIdAndPropertyId(user.getId(), propertyId);
        if (existing.isPresent()) {
            favoriteRepository.delete(existing.get());
            return false; // removed
        } else {
            favoriteRepository.save(Favorite.builder()
                    .user(user)
                    .property(property)
                    .build());
            return true; // saved
        }
    }

    public boolean isFavorited(Long propertyId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return favoriteRepository.existsByUserIdAndPropertyId(user.getId(), propertyId);
    }

    @Transactional(readOnly = true)
    public List<FavoriteResponse> getMyFavorites(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return favoriteRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private FavoriteResponse toResponse(Favorite f) {
        Property p = f.getProperty();
        String primaryImage = p.getImages().stream()
                .filter(PropertyImage::isPrimary)
                .map(PropertyImage::getImageUrl)
                .findFirst()
                .orElse(null);

        return FavoriteResponse.builder()
                .id(f.getId())
                .propertyId(p.getId())
                .propertyTitle(p.getTitle())
                .propertyAddress(p.getAddress())
                .propertyCity(p.getCity())
                .pricePerMonth(p.getPricePerMonth())
                .primaryImageUrl(primaryImage)
                .propertyType(p.getType().name())
                .propertyStatus(p.getStatus().name())
                .savedAt(f.getCreatedAt())
                .build();
    }
}