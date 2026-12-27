package com.rentHub.analytics.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class StudentAnalyticsResponse {
    private long totalBookings;
    private long pendingBookings;
    private long confirmedBookings;
    private long savedProperties;
    private long unreadMessages;
    private long unreadNotifications;
}
