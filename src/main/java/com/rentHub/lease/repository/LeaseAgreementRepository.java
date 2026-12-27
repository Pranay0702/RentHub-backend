package com.rentHub.lease.repository;

import com.rentHub.lease.entity.LeaseAgreement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LeaseAgreementRepository extends JpaRepository<LeaseAgreement, UUID> {
    Optional<LeaseAgreement> findByBooking_Id(UUID bookingId);

    java.util.List<LeaseAgreement> findByDocumentUrlStartingWith(String prefix);
}
