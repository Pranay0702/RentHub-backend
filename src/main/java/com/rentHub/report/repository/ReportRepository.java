package com.rentHub.report.repository;

import com.rentHub.report.entity.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReportRepository extends JpaRepository<Report, UUID> {

    boolean existsByReporter_IdAndProperty_IdAndStatus(
            UUID reporterId, UUID propertyId, Report.ReportStatus status);

    List<Report> findAllByOrderByCreatedAtDesc();

    List<Report> findByStatusOrderByCreatedAtDesc(Report.ReportStatus status);

    long countByStatus(Report.ReportStatus status);
}
