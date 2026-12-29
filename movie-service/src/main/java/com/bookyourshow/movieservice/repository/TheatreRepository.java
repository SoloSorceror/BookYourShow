package com.bookyourshow.movieservice.repository;

import com.bookyourshow.movieservice.entity.Theatre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TheatreRepository extends JpaRepository<Theatre, Long> {

    @Query("""
            SELECT t FROM Theatre t
            WHERE (:city IS NULL OR LOWER(t.city) = LOWER(:city))
              AND (:name IS NULL OR LOWER(t.name) LIKE LOWER(CONCAT('%', :name, '%')))
            ORDER BY t.city ASC, t.name ASC
            """)
    List<Theatre> searchTheatres(
            @Param("city") String city,
            @Param("name") String name
    );

    boolean existsByNameIgnoreCaseAndCityIgnoreCase(String name, String city);
}
