package com.rentHub.payment.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class PaymentInitiationResponse {
    private PaymentResponse payment;
    /** Online payments only: where the browser goes next. */
    private String checkoutUrl;
    /** Posted to {@link #checkoutUrl} as a form (eSewa). Null when it is a normal link (Khalti). */
    private Map<String, String> formFields;
}
