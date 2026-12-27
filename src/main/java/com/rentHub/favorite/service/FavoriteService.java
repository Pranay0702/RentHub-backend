package com.rentHub.favorite.service;

import java.util.function.Function;
import java.util.Map;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.favorite.dto.FavoriteResponse;
import com.rentHub.favorite.entity.Favorite;
import com.rentHub.favorite.repository.FavoriteRepository;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.service.PropertyService;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyService propertyService;

    @Transactional
    public boolean toggle(UUID propertyId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return favoriteRepository.findByUser_IdAndProperty_Id(user.getId(), propertyId)
                .map(fav -> {
                    favoriteRepository.delete(fav);
                    return false;
                })
                .orElseGet(() -> {
                    var property = propertyRepository.findById(propertyId)
                            .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
                    favoriteRepository.save(Favorite.builder().user(user).property(property).build());
                    return true;
                });
    }

    @Transactional(readOnly = true)
    public boolean isFavorite(UUID propertyId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return favoriteRepository.existsByUser_IdAndProperty_Id(user.getId(), propertyId);
    }

    @Transactional(readOnly = true)
    public List<FavoriteResponse> getMyFavorites(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<Favorite> favorites = favoriteRepository.findByUser_IdOrderByCreatedAtDesc(user.getId()).stream()
                .filter(f -> f.getProperty().isActive() && !f.getProperty().isDeleted())
                .toList();
        Map<UUID, PropertyResponse> listings = propertyService
                .toResponses(favorites.stream().map(Favorite::getProperty).toList(), null).stream()
                .collect(Collectors.toMap(PropertyResponse::getId, Function.identity()));
        return favorites.stream()
                .map(f -> {
                    var prop = listings.get(f.getProperty().getId());
                    String imageUrl = null;
                    if (prop.getImages() != null && !prop.getImages().isEmpty()) {
                        imageUrl = prop.getImages().stream()
                                .filter(img -> img.isPrimary() || img.isCover())
                                .findFirst()
                                .map(PropertyResponse.ImageDto::getImageUrl)
                                .orElse(prop.getImages().get(0).getImageUrl());
                    }
                    return FavoriteResponse.builder()
                            .id(f.getId())
                            .propertyId(f.getProperty().getId())
                            .property(prop)
                            .createdAt(f.getCreatedAt())
                            .propertyTitle(prop.getTitle())
                            .propertyAddress(prop.getAddress() != null ? prop.getAddress() : prop.getFullAddress())
                            .propertyCity(prop.getCity())
                            .pricePerMonth(prop.getPricePerMonth() != null ? prop.getPricePerMonth() : prop.getRentAmount())
                            .primaryImageUrl(imageUrl)
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public void remove(UUID propertyId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        favoriteRepository.findByUser_IdAndProperty_Id(user.getId(), propertyId)
                .ifPresent(favoriteRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<UUID> getMyFavoriteIds(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return favoriteRepository.findPropertyIdsByUserId(user.getId());
    }
}
