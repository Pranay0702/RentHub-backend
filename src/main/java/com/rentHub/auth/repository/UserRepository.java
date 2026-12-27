package com.rentHub.auth.repository;

import com.rentHub.auth.entity.User;
import com.rentHub.shared.exception.ResourceNotFoundException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    @Query("SELECT u FROM User u WHERE u.email = :email")
    Optional<User> findByExactEmail(@Param("email") String email);

    Optional<User> findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(String email);

    /** E-mail addresses are not case-sensitive in practice; an exact match wins for old mixed-case rows. */
    default Optional<User> findByEmail(String email) {
        return findByExactEmail(email).or(() -> findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(email));
    }

    /** For the signed-in user, whose account is expected to exist. */
    default User getByEmail(String email) {
        return findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    Optional<User> findByResetToken(String resetToken);
    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, UUID id);
    List<User> findByRole(User.Role role);
    long countByRole(User.Role role);
}
