package com.rentHub.recommendation.service;

import com.rentHub.analytics.repository.PropertyViewRepository;
import com.rentHub.auth.entity.StudentProfile;
import com.rentHub.auth.entity.User;
import com.rentHub.auth.repository.StudentProfileRepository;
import com.rentHub.auth.repository.UserRepository;
import com.rentHub.booking.repository.BookingRepository;
import com.rentHub.favorite.repository.FavoriteRepository;
import com.rentHub.property.dto.PropertyResponse;
import com.rentHub.property.entity.Property;
import com.rentHub.property.repository.PropertyRepository;
import com.rentHub.property.service.PropertyService;
import com.rentHub.property.spec.PropertySpecification;
import com.rentHub.recommendation.entity.SearchHistory;
import com.rentHub.recommendation.repository.SearchHistoryRepository;
import com.rentHub.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Content-based recommendations. A student's recent searches, saved and viewed listings and profile are turned
 * into weighted preferences (city, type, amenities, budget); available listings are ranked by how well they match.
 */
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final int RESULTS = 8;
    private static final int CANDIDATES = 200;
    private static final double SAVED_WEIGHT = 3, SEARCH_WEIGHT = 2, PROFILE_WEIGHT = 2, VIEW_WEIGHT = 1;

    private final SearchHistoryRepository searchHistoryRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final FavoriteRepository favoriteRepository;
    private final PropertyViewRepository propertyViewRepository;
    private final BookingRepository bookingRepository;
    private final PropertyService propertyService;

    @Transactional(readOnly = true)
    public List<PropertyResponse> recommendForUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Set<UUID> exclude = new HashSet<>();
        Preferences preferences = collectPreferences(user, exclude);
        bookingRepository.findByStudent_IdOrderByCreatedAtDesc(user.getId())
                .forEach(b -> exclude.add(b.getProperty().getId()));

        List<Match> best = propertyRepository.findAll(Specification.where(PropertySpecification.activeAvailable()),
                        PageRequest.of(0, CANDIDATES, Sort.by(Sort.Direction.DESC, "createdAt")))
                .stream()
                .filter(p -> !exclude.contains(p.getId()))
                .map(p -> preferences.score(p))
                // The sort is stable, so equal scores (and new students) keep newest-first order
                .sorted(Comparator.comparingDouble(Match::score).reversed())
                .limit(RESULTS)
                .toList();
        List<PropertyResponse> responses = propertyService.toResponses(best.stream().map(Match::property).toList(), null);
        for (int i = 0; i < best.size(); i++) {
            responses.get(i).setRecommendationReason(best.get(i).reason());
        }
        return responses;
    }

    private Preferences collectPreferences(User user, Set<UUID> alreadySaved) {
        Preferences prefs = new Preferences();
        List<SearchHistory> searches = searchHistoryRepository.findTop10ByUser_IdOrderBySearchedAtDesc(user.getId());
        for (int i = 0; i < searches.size(); i++) {
            Map<String, Object> filters = searches.get(i).getFilters();
            if (filters == null) continue;
            double weight = SEARCH_WEIGHT * (1.0 - i / 12.0); // newer searches count more
            prefs.addCity(text(filters, "city"), weight);
            prefs.addType(text(filters, "type"), weight);
            prefs.addBudget(number(filters, "minPrice"), number(filters, "maxPrice"));
        }
        favoriteRepository.findByUser_IdOrderByCreatedAtDesc(user.getId()).stream().limit(20).forEach(f -> {
            alreadySaved.add(f.getProperty().getId());
            prefs.addListing(f.getProperty(), SAVED_WEIGHT);
        });
        propertyViewRepository.findTop20ByUser_IdOrderByViewedAtDesc(user.getId())
                .forEach(v -> prefs.addListing(v.getProperty(), VIEW_WEIGHT));
        studentProfileRepository.findByUser_Id(user.getId()).ifPresent((StudentProfile p) -> {
            prefs.addCity(p.getPreferredLocation(), PROFILE_WEIGHT);
            if (p.getBudgetMin() != null || p.getBudgetMax() != null) {
                prefs.setBudget(p.getBudgetMin(), p.getBudgetMax()); // stated budget beats a guessed one
            }
        });
        return prefs;
    }

    @Transactional(readOnly = true)
    public List<PropertyResponse> similarProperties(UUID propertyId) {
        Property source = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found"));
        Preferences prefs = new Preferences();
        prefs.addListing(source, SAVED_WEIGHT);
        return propertyService.toResponses(propertyRepository.findAll(
                        Specification.where(PropertySpecification.activeAvailable())
                                .and(PropertySpecification.cityContains(source.getCity()))
                                .and((root, query, cb) -> cb.notEqual(root.get("id"), propertyId)),
                        PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "createdAt")))
                .stream()
                .map(prefs::score)
                .sorted(Comparator.comparingDouble(Match::score).reversed())
                .limit(6)
                .map(Match::property)
                .toList(), null);
    }

    private static String text(Map<String, Object> filters, String key) {
        return filters.get(key) != null ? filters.get(key).toString() : null;
    }

    private static BigDecimal number(Map<String, Object> filters, String key) {
        try {
            return filters.get(key) != null ? new BigDecimal(filters.get(key).toString()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    record Match(Property property, double score, String reason) {}

    /** Weighted preferences, each normalised to 0..1 before it is combined into a score. */
    static class Preferences {
        private final Map<String, Double> cities = new HashMap<>();
        private final Map<String, Double> types = new HashMap<>();
        private final Map<UUID, Double> amenities = new HashMap<>();
        private BigDecimal budgetMin;
        private BigDecimal budgetMax;

        void addCity(String city, double weight) {
            if (city != null && !city.isBlank()) cities.merge(key(city), weight, Double::sum);
        }

        void addType(String type, double weight) {
            if (type != null && !type.isBlank()) types.merge(key(type), weight, Double::sum);
        }

        /** Only the most recent search that had a budget is used. */
        void addBudget(BigDecimal min, BigDecimal max) {
            if (budgetMin == null && budgetMax == null) setBudget(min, max);
        }

        void setBudget(BigDecimal min, BigDecimal max) {
            budgetMin = min;
            budgetMax = max;
        }

        void addListing(Property p, double weight) {
            addCity(p.getCity(), weight);
            addType(p.getPropertyType().name(), weight);
            p.getAmenities().forEach(a -> amenities.merge(a.getId(), weight, Double::sum));
        }

        Match score(Property p) {
            double city = p.getCity() == null ? 0 : share(cities, key(p.getCity()));
            double type = share(types, key(p.getPropertyType().name()));
            double amenity = amenities.isEmpty() ? 0 : p.getAmenities().stream()
                    .mapToDouble(a -> amenities.getOrDefault(a.getId(), 0.0)).sum()
                    / amenities.values().stream().mapToDouble(Double::doubleValue).sum();
            double budget = budgetFit(p.getRentAmount());

            List<String> reasons = new ArrayList<>();
            if (city > 0) reasons.add("in " + p.getCity());
            if (budget == 1) reasons.add("within your budget");
            if (type > 0) reasons.add("the type you look for");
            return new Match(p, 4 * city + 3 * budget + 2 * type + amenity,
                    reasons.isEmpty() ? null : capitalise(reasons.stream().limit(2).collect(Collectors.joining(" and "))));
        }

        private double budgetFit(BigDecimal rent) {
            if (budgetMin == null && budgetMax == null) return 0;
            if (budgetMax != null && rent.compareTo(budgetMax) > 0) {
                double over = rent.doubleValue() / Math.max(budgetMax.doubleValue(), 1) - 1;
                return over < 0.15 ? 0.4 : -0.5; // slightly over is still worth showing, far over is not
            }
            return budgetMin != null && rent.compareTo(budgetMin) < 0 ? 0.6 : 1;
        }

        private static double share(Map<String, Double> weights, String key) {
            double max = weights.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
            return max == 0 ? 0 : weights.getOrDefault(key, 0.0) / max;
        }

        private static String key(String value) {
            return value.trim().toLowerCase(Locale.ROOT);
        }

        private static String capitalise(String s) {
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }
}
