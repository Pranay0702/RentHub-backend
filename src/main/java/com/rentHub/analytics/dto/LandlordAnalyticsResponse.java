package com.rentHub.analytics.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LandlordAnalyticsResponse {
    private long totalProperties;
    private long activeListings;
    private long totalBookings;
    private long pendingBookings;
    private long totalViews;
    private long totalInquiries;
    /** Combined monthly rent of current tenants. */
    private long monthlyRent;
    /** Payments actually completed through RentHub. */
    private long receivedPayments;
}
