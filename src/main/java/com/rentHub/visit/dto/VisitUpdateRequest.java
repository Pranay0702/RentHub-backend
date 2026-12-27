package com.rentHub.visit.dto;

import com.rentHub.visit.entity.VisitStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.Instant;

@Data
public class VisitUpdateRequest {
    /** ACCEPTED, DECLINED, PROPOSED or CANCELLED */
    @NotNull(message = "Choose what to do with this visit")
    private VisitStatus status;

    /** Needed only when another time is proposed. */
    private Instant visitAt;

    @Size(max = 500)
    private String note;
}
