package com.bookyourshow.movieservice.repository;

import com.bookyourshow.movieservice.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MovieRepository extends JpaRepository<Movie, Long> {

    @Query("""
            SELECT m FROM Movie m
            WHERE (:title IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :title, '%')))
              AND (:genre IS NULL OR LOWER(m.genre) = LOWER(:genre))
              AND (:language IS NULL OR LOWER(m.language) = LOWER(:language))
            ORDER BY m.createdAt DESC
            """)
    List<Movie> searchMovies(
            @Param("title") String title,
            @Param("genre") String genre,
            @Param("language") String language
    );

    boolean existsByTitleIgnoreCaseAndLanguageIgnoreCase(String title, String language);
}
