package com.rentHub.payment.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class PaymentInitiationResponse {
    private PaymentResponse payment;
    /** eSewa only: the browser posts {@link #formFields} to this address. */
    private String formUrl;
    private Map<String, String> formFields;
}
