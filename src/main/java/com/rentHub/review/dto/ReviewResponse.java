package com.rentHub.review.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewResponse {
    private Long id;
    private Long propertyId;
    private Long reviewerId;
    private String reviewerName;
    private Integer rating;
    private String comment;
    private boolean verifiedStay;
    private LocalDateTime createdAt;
}