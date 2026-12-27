package com.rentHub.favorite.repository;

import com.rentHub.favorite.entity.Favorite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FavoriteRepository extends JpaRepository<Favorite, UUID> {
    Optional<Favorite> findByUser_IdAndProperty_Id(UUID userId, UUID propertyId);
    boolean existsByUser_IdAndProperty_Id(UUID userId, UUID propertyId);
    List<Favorite> findByUser_IdOrderByCreatedAtDesc(UUID userId);

    long countByUser_Id(UUID userId);

    @org.springframework.data.jpa.repository.Query(
            "SELECT f.property.id FROM Favorite f WHERE f.user.id = :userId AND f.property.active = true AND f.property.deleted = false")
    List<UUID> findPropertyIdsByUserId(@org.springframework.data.repository.query.Param("userId") UUID userId);
}
