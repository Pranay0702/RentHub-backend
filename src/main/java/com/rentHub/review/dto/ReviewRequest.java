package com.rentHub.review.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class ReviewRequest {
    @NotNull private UUID propertyId;
    @NotNull @Min(1) @Max(5) private Integer rating;
    @Size(max = 2000)
    private String comment;
}
