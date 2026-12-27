package com.rentHub.payment.dto;

/** A way to pay that is switched on. In test mode no real money is moved. */
public record PaymentMethodResponse(String method, String label, boolean testMode) {}
