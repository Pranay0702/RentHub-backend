package com.rentHub.payment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class EsewaVerifyRequest {
    /** The Base64 "data" value eSewa adds to the success URL. */
    @NotBlank(message = "Payment response is missing")
    private String data;
}
