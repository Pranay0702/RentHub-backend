package com.rentHub.college.repository;

import org.springframework.data.jpa.repository.Query;
import com.rentHub.college.entity.College;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CollegeRepository extends JpaRepository<College, UUID> {
    List<College> findByCityIgnoreCaseOrderByNameAsc(String city);
    List<College> findAllByOrderByNameAsc();

    /** Every city with a college or an open listing, busiest first, with the middle of its places for the map. */
    @Query(nativeQuery = true, value = """
            SELECT INITCAP(TRIM(city)) AS name, AVG(latitude) AS latitude, AVG(longitude) AS longitude
            FROM (SELECT city, latitude, longitude, 0 AS listing FROM colleges
                  UNION ALL
                  SELECT city, latitude, longitude, 1 FROM properties
                  WHERE is_active AND NOT is_deleted AND NOT admin_rejected) places
            WHERE TRIM(city) <> '' AND latitude IS NOT NULL AND longitude IS NOT NULL
            GROUP BY INITCAP(TRIM(city))
            ORDER BY SUM(listing) DESC, name
            LIMIT 50""")
    List<CityView> findCities();

    interface CityView {
        String getName();
        Double getLatitude();
        Double getLongitude();
    }
}
