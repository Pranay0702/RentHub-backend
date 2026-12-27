package com.rentHub.property.spec;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import com.rentHub.shared.util.GeoUtils;
import com.rentHub.college.entity.College;
import com.rentHub.property.entity.Amenity;
import com.rentHub.property.entity.Property;
import com.rentHub.shared.exception.BadRequestException;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

public final class PropertySpecification {

    private PropertySpecification() {}

    public static Specification<Property> activeAvailable() {
        return (root, query, cb) -> cb.and(
                cb.isTrue(root.get("active")),
                cb.isFalse(root.get("adminRejected")),
                cb.isFalse(root.get("deleted")),
                cb.isTrue(root.get("landlord").get("active")),
                cb.equal(root.get("availabilityStatus"), Property.AvailabilityStatus.AVAILABLE)
        );
    }

    public static Specification<Property> cityContains(String city) {
        if (city == null || city.isBlank()) return null;
        String pattern = like(city);
        return (root, query, cb) -> cb.like(cb.lower(root.get("city")), pattern, '\\');
    }

    public static Specification<Property> areaContains(String area) {
        if (area == null || area.isBlank()) return null;
        String pattern = like(area);
        return (root, query, cb) -> cb.like(cb.lower(root.get("area")), pattern, '\\');
    }

    public static Specification<Property> typeEquals(String type) {
        Property.PropertyType value = parse(Property.PropertyType.class, type, "property type");
        return value == null ? null : (root, query, cb) -> cb.equal(root.get("propertyType"), value);
    }

    public static Specification<Property> furnishingEquals(String furnishing) {
        Property.FurnishingStatus value = parse(Property.FurnishingStatus.class, furnishing, "furnishing");
        return value == null ? null : (root, query, cb) -> cb.equal(root.get("furnishingStatus"), value);
    }

    public static Specification<Property> atLeast(String field, Integer min) {
        return min == null ? null : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get(field), min);
    }

    public static Specification<Property> insideArea(BigDecimal south, BigDecimal west, BigDecimal north, BigDecimal east) {
        if (south == null || west == null || north == null || east == null) return null;
        return (root, query, cb) -> cb.and(
                cb.between(root.get("latitude"), south, north),
                cb.between(root.get("longitude"), west, east));
    }

    public static Specification<Property> listedBetween(LocalDateTime after, LocalDateTime until) {
        return (root, query, cb) -> cb.and(
                cb.greaterThan(root.get("createdAt"), after),
                cb.lessThanOrEqualTo(root.get("createdAt"), until));
    }

    /** Within a distance of a college, calculated by the database (haversine formula) so paging works there too. */
    public static Specification<Property> near(College college, double radiusKm) {
        double lat = Math.toRadians(college.getLatitude().doubleValue());
        double lon = Math.toRadians(college.getLongitude().doubleValue());
        double limit = Math.pow(Math.sin(Math.min(radiusKm / (2 * GeoUtils.EARTH_RADIUS_KM), Math.PI / 2)), 2);
        return (root, query, cb) -> {
            Expression<Double> pLat = cb.function("radians", Double.class, root.get("latitude").as(Double.class));
            Expression<Double> pLon = cb.function("radians", Double.class, root.get("longitude").as(Double.class));
            Expression<Double> latPart = halfSineSquared(cb, cb.diff(pLat, lat));
            Expression<Double> lonPart = halfSineSquared(cb, cb.diff(pLon, lon));
            Expression<Double> scale = cb.prod(cb.function("cos", Double.class, pLat), Math.cos(lat));
            return cb.lessThanOrEqualTo(cb.sum(latPart, cb.prod(scale, lonPart)), limit);
        };
    }

    private static Expression<Double> halfSineSquared(CriteriaBuilder cb, Expression<Double> angle) {
        Expression<Double> sine = cb.function("sin", Double.class, cb.prod(angle, 0.5));
        return cb.prod(sine, sine);
    }

    public static Specification<Property> rentBetween(BigDecimal min, BigDecimal max) {
        return (root, query, cb) -> {
            if (min != null && max != null) {
                return cb.between(root.get("rentAmount"), min, max);
            }
            if (min != null) {
                return cb.greaterThanOrEqualTo(root.get("rentAmount"), min);
            }
            if (max != null) {
                return cb.lessThanOrEqualTo(root.get("rentAmount"), max);
            }
            return cb.conjunction();
        };
    }

    public static Specification<Property> keyword(String keyword) {
        if (keyword == null || keyword.isBlank()) return null;
        String pattern = like(keyword);
        return (root, query, cb) -> cb.or(
                Stream.of("title", "fullAddress", "description", "city", "area")
                        .map(field -> cb.like(cb.lower(root.get(field)), pattern, '\\'))
                        .toArray(Predicate[]::new));
    }

    /** The listing must offer every requested amenity. */
    public static Specification<Property> hasAllAmenities(List<UUID> amenityIds) {
        if (amenityIds == null || amenityIds.isEmpty()) return null;
        Set<UUID> wanted = new HashSet<>(amenityIds);
        return (root, query, cb) -> {
            Subquery<Long> count = query.subquery(Long.class);
            Root<Property> self = count.correlate(root);
            Join<Property, Amenity> amenity = self.join("amenities");
            count.select(cb.count(amenity)).where(amenity.get("id").in(wanted));
            return cb.equal(count, (long) wanted.size());
        };
    }

    public static Specification<Property> genderPreference(String gender) {
        Property.GenderPreference value = parse(Property.GenderPreference.class, gender, "gender preference");
        // ANY means "no restriction", so it does not narrow the results
        if (value == null || value == Property.GenderPreference.ANY) return null;
        return (root, query, cb) -> root.get("genderPreference").in(value, Property.GenderPreference.ANY);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String label) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown " + label + ": " + value);
        }
    }

    private static String like(String text) {
        String escaped = text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
