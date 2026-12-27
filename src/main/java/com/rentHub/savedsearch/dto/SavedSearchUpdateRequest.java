package com.rentHub.savedsearch.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SavedSearchUpdateRequest {
    @NotNull(message = "Choose whether to send e-mails")
    private Boolean emailAlerts;
}
