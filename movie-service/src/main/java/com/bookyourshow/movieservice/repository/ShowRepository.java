package com.bookyourshow.movieservice.repository;

import com.bookyourshow.movieservice.entity.Show;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ShowRepository extends JpaRepository<Show, Long> {

    @EntityGraph(attributePaths = {"movie", "theatre"})
    Optional<Show> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"movie", "theatre"})
    @Query("""
            SELECT s FROM Show s
            WHERE (:movieId IS NULL OR s.movie.id = :movieId)
              AND (:theatreId IS NULL OR s.theatre.id = :theatreId)
              AND (:city IS NULL OR LOWER(s.theatre.city) = LOWER(:city))
              AND (:after IS NULL OR s.showTime > :after)
            ORDER BY s.showTime ASC
            """)
    List<Show> searchShows(
            @Param("movieId") Long movieId,
            @Param("theatreId") Long theatreId,
            @Param("city") String city,
            @Param("after") LocalDateTime after
    );

    boolean existsByTheatreIdAndScreenNameIgnoreCaseAndShowTime(
            Long theatreId,
            String screenName,
            LocalDateTime showTime
    );
}
