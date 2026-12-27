package com.rentHub.notification.entity;

/** What a notification is about. The web client picks its icon and link from the name. */
public enum NotificationType {
    ACCOUNT_STATUS,
    PROPERTY_REJECTED,
    PROPERTY_RESTORED,
    VERIFICATION_APPROVED,
    VERIFICATION_REJECTED,
    VERIFICATION_REQUEST,
    REPORT_RESOLVED,
    PAYMENT_SUCCESS,
    PAYMENT_PENDING,
    PAYMENT_DUE,
    BOOKING_REQUEST,
    BOOKING_APPROVED,
    BOOKING_REJECTED,
    BOOKING_CANCELLED,
    NEW_MESSAGE,
    TENANCY_NOTICE,
    TENANCY_ENDED,
    LEASE_SIGNED,
    NEW_MATCHES,
    VISIT
}
