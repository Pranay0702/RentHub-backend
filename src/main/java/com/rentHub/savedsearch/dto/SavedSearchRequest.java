package com.rentHub.savedsearch.dto;

import com.rentHub.property.dto.PropertySearchCriteria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SavedSearchRequest {
    @NotBlank(message = "Give this search a name")
    @Size(max = 100)
    private String name;

    /** The same names as the query parameters of {@code GET /api/properties}. */
    @NotNull(message = "Choose at least one filter")
    private PropertySearchCriteria filters;
}
