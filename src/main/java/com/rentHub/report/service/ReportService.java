package com.rentHub.report.service;

import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.notification.service.NotificationService;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.service.PropertyService;
import com.rentHub.report.dto.ReportRequest;
import com.rentHub.report.dto.ReportResponse;
import com.rentHub.report.entity.Report;
import com.rentHub.report.repository.ReportRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final PropertyService propertyService;
    private final NotificationService notificationService;

    @Transactional
    public ReportResponse submitReport(ReportRequest request, String reporterEmail) {
        User reporter = userRepository.findByEmail(reporterEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        var property = propertyRepository.findById(request.getPropertyId())
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));

        if (reportRepository.existsByReporter_IdAndProperty_IdAndStatus(
                reporter.getId(), request.getPropertyId(), Report.ReportStatus.PENDING)) {
            throw new BadRequestException("You have already reported this property");
        }

        if (property.getLandlord().getId().equals(reporter.getId())) {
            throw new BadRequestException("You cannot report your own listing");
        }
        Report report = Report.builder()
                .reporter(reporter)
                .property(property)
                .reason(request.getReason())
                .build();

        return toResponse(reportRepository.save(report));
    }

    @Transactional(readOnly = true)
    public List<ReportResponse> getAllReports() {
        return reportRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ReportResponse> getPendingReports() {
        return reportRepository.findByStatusOrderByCreatedAtDesc(Report.ReportStatus.PENDING)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    /** Approving a report takes the listing down; rejecting it leaves the listing as it is. */
    @Transactional
    public ReportResponse updateStatus(UUID reportId, String status) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found"));
        boolean upheld = switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "APPROVED" -> true;
            case "REJECTED" -> false;
            default -> throw new BadRequestException("Invalid status: " + status);
        };
        if (report.getStatus() != Report.ReportStatus.PENDING) {
            throw new BadRequestException("This report has already been reviewed");
        }
        report.setStatus(upheld ? Report.ReportStatus.APPROVED : Report.ReportStatus.REJECTED);
        reportRepository.save(report);
        var property = report.getProperty();
        if (upheld && !property.isAdminRejected() && !property.isDeleted()) {
            propertyService.rejectByAdmin(property.getId(), "Reported by a user: " + report.getReason());
        }
        notificationService.notifyReportResolved(
                report.getReporter(), property.getTitle(), upheld, property.getId());
        return toResponse(report);
    }

    private ReportResponse toResponse(Report r) {
        return ReportResponse.builder()
                .id(r.getId())
                .propertyId(r.getProperty().getId())
                .propertyTitle(r.getProperty().getTitle())
                .reporterId(r.getReporter().getId())
                .reporterName(r.getReporter().getFullName())
                .reason(r.getReason())
                .status(r.getStatus().name())
                .createdAt(r.getCreatedAt())
                .build();
    }
}
