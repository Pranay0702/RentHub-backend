package com.rentHub.admin.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdminStatsResponse {
    private long totalUsers;
    private long totalStudents;
    private long totalLandlords;
    private long totalProperties;
    private long totalBookings;
    private long pendingVerifications;
    private long pendingReports;
}
