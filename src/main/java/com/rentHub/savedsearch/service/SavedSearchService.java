package com.rentHub.savedsearch.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.property.dto.PropertySearchCriteria;
import com.rentHub.property.service.PropertySearchService;
import com.rentHub.savedsearch.dto.SavedSearchRequest;
import com.rentHub.savedsearch.dto.SavedSearchResponse;
import com.rentHub.savedsearch.entity.SavedSearch;
import com.rentHub.savedsearch.repository.SavedSearchRepository;
import com.rentHub.shared.exception.BadRequestException;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Searches a student keeps, so {@link SavedSearchAlertJob} can tell them about new homes. */
@Service
@RequiredArgsConstructor
public class SavedSearchService {

    static final int MAX_PER_STUDENT = 10;
    private static final int MAX_FILTER_LENGTH = 2000;
    private static final Set<String> NOT_FILTERS = Set.of("page", "size", "sort");
    private static final TypeReference<Map<String, Object>> JSON_MAP = new TypeReference<>() {};

    private final SavedSearchRepository savedSearchRepository;
    private final UserRepository userRepository;
    private final PropertySearchService searchService;
    private final ObjectMapper objectMapper;

    @Transactional
    public SavedSearchResponse save(SavedSearchRequest request, String email) {
        PropertySearchCriteria criteria = request.getFilters();
        if (!criteria.hasFilters() && !criteria.hasMapArea()) {
            throw new BadRequestException("Choose at least one filter before saving a search");
        }
        long matches = searchService.count(criteria); // also refuses filters that do not exist
        Map<String, Object> filters = toFilters(criteria);
        if (filters.toString().length() > MAX_FILTER_LENGTH) {
            throw new BadRequestException("This search has too many filters to save");
        }

        User user = userRepository.getByEmail(email);
        List<SavedSearch> existing = savedSearchRepository.findByUser_IdOrderByCreatedAtDesc(user.getId());
        if (existing.stream().anyMatch(s -> toFilters(toCriteria(s)).equals(filters))) {
            throw new BadRequestException("You have already saved this search");
        }
        if (existing.size() >= MAX_PER_STUDENT) {
            throw new BadRequestException("You can save up to " + MAX_PER_STUDENT + " searches. Remove one first.");
        }
        return toResponse(savedSearchRepository.save(SavedSearch.builder()
                .user(user)
                .name(request.getName().trim())
                .filters(filters)
                .checkedUntil(LocalDateTime.now())
                .build()), matches);
    }

    @Transactional(readOnly = true)
    public List<SavedSearchResponse> getMine(String email) {
        return savedSearchRepository.findByUser_IdOrderByCreatedAtDesc(userRepository.getByEmail(email).getId())
                .stream().map(s -> toResponse(s, searchService.count(toCriteria(s)))).toList();
    }

    @Transactional
    public SavedSearchResponse setEmailAlerts(UUID id, boolean emailAlerts, String email) {
        SavedSearch search = getOwn(id, email);
        search.setEmailAlerts(emailAlerts);
        return toResponse(search, searchService.count(toCriteria(search)));
    }

    @Transactional
    public void delete(UUID id, String email) {
        savedSearchRepository.delete(getOwn(id, email));
    }

    PropertySearchCriteria toCriteria(SavedSearch search) {
        return objectMapper.convertValue(search.getFilters(), PropertySearchCriteria.class);
    }

    private Map<String, Object> toFilters(PropertySearchCriteria criteria) {
        Map<String, Object> filters = objectMapper.convertValue(criteria, JSON_MAP);
        filters.entrySet().removeIf(e -> NOT_FILTERS.contains(e.getKey())
                || e.getValue() == null || e.getValue().toString().isBlank());
        return filters;
    }

    private SavedSearch getOwn(UUID id, String email) {
        return savedSearchRepository.findByIdAndUser_Id(id, userRepository.getByEmail(email).getId())
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found"));
    }

    private static SavedSearchResponse toResponse(SavedSearch search, long matchCount) {
        return SavedSearchResponse.builder()
                .id(search.getId())
                .name(search.getName())
                .filters(search.getFilters())
                .emailAlerts(search.isEmailAlerts())
                .matchCount(matchCount)
                .createdAt(search.getCreatedAt())
                .build();
    }
}
