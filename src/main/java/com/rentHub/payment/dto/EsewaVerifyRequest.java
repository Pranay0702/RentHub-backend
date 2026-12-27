package com.rentHub.payment.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class EsewaVerifyRequest {
    /** The Base64 "data" value eSewa adds to the success URL. */
    @NotBlank(message = "Payment response is missing")
    @Size(max = 5000)
    private String data;
}
