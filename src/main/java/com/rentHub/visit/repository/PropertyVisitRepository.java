package com.rentHub.visit.repository;

import com.rentHub.visit.entity.PropertyVisit;
import com.rentHub.visit.entity.VisitStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PropertyVisitRepository extends JpaRepository<PropertyVisit, UUID> {

    List<PropertyVisit> findByStudent_IdOrderByVisitAtDesc(UUID studentId);

    List<PropertyVisit> findByProperty_Landlord_IdOrderByVisitAtDesc(UUID landlordId);

    /** The landlord and the student may answer at the same moment, so a change waits for the other to finish. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM PropertyVisit v WHERE v.id = :id")
    Optional<PropertyVisit> findByIdWithLock(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<PropertyVisit> findByStatusInAndVisitAtBefore(Collection<VisitStatus> statuses, Instant time);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<PropertyVisit> findByStatusAndRemindedFalseAndVisitAtBetween(VisitStatus status, Instant from, Instant to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<PropertyVisit> findByProperty_IdAndStatusIn(UUID propertyId, Collection<VisitStatus> statuses);

    boolean existsByProperty_IdAndStudent_IdAndStatusInAndVisitAtAfter(
            UUID propertyId, UUID studentId, Collection<VisitStatus> statuses, Instant time);

}
