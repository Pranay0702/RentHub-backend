package com.rentHub.savedsearch.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class SavedSearchResponse {
    private UUID id;
    private String name;
    private Map<String, Object> filters;
    private boolean emailAlerts;
    /** Homes that fit right now. */
    private long matchCount;
    private LocalDateTime createdAt;
}
