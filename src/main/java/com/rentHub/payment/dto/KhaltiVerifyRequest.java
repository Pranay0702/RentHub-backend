package com.rentHub.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class KhaltiVerifyRequest {
    /** The payment id Khalti adds to the return address. */
    @NotBlank(message = "Payment response is missing")
    @Size(max = 100)
    private String pidx;
}
