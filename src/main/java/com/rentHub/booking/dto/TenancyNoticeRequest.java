package com.rentHub.booking.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TenancyNoticeRequest {
    @Size(max = 1000)
    @NotBlank private String message;
    @NotNull @Min(7) @Max(30) private Integer noticeDays;
}
