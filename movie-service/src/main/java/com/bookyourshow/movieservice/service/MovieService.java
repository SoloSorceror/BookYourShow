package com.bookyourshow.movieservice.service;

import com.bookyourshow.movieservice.config.RedisConfig;
import com.bookyourshow.movieservice.dto.MovieRequest;
import com.bookyourshow.movieservice.dto.MovieResponse;
import com.bookyourshow.movieservice.entity.Movie;
import com.bookyourshow.movieservice.exception.ApiException;
import com.bookyourshow.movieservice.repository.MovieRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MovieService {

    private final MovieRepository movieRepository;

    @Transactional
    @CacheEvict(value = RedisConfig.MOVIES_CACHE, allEntries = true)
    public MovieResponse createMovie(MovieRequest request) {
        String title = request.getTitle().trim();
        String genre = request.getGenre().trim();
        String language = request.getLanguage().trim();
        String description = normalizeOptional(request.getDescription());

        log.info("Creating movie: title='{}', language='{}'", title, language);

        if (movieRepository.existsByTitleIgnoreCaseAndLanguageIgnoreCase(title, language)) {
            log.warn("Movie creation failed - duplicate movie: title='{}', language='{}'", title, language);
            throw new ApiException(HttpStatus.CONFLICT, "Movie already exists with this title and language");
        }

        Movie movie = Movie.builder()
                .title(title)
                .genre(genre)
                .language(language)
                .durationMinutes(request.getDurationMinutes())
                .description(description)
                .build();

        Movie savedMovie = movieRepository.save(movie);
        log.info("Movie created successfully with id: {}", savedMovie.getId());

        return mapToResponse(savedMovie);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = RedisConfig.MOVIES_CACHE, key = "(#title ?: '') + '|' + (#genre ?: '') + '|' + (#language ?: '')")
    public List<MovieResponse> getMovies(String title, String genre, String language) {
        return movieRepository.searchMovies(
                        normalizeOptional(title),
                        normalizeOptional(genre),
                        normalizeOptional(language)
                )
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = RedisConfig.MOVIE_CACHE, key = "#id")
    public MovieResponse getMovieById(Long id) {
        return mapToResponse(findMovieOrThrow(id));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = RedisConfig.MOVIE_CACHE, key = "#id"),
            @CacheEvict(value = RedisConfig.MOVIES_CACHE, allEntries = true),
            @CacheEvict(value = RedisConfig.SHOW_CACHE, allEntries = true),
            @CacheEvict(value = RedisConfig.SHOWS_CACHE, allEntries = true)
    })
    public MovieResponse updateMovie(Long id, MovieRequest request) {
        Movie movie = findMovieOrThrow(id);

        String title = request.getTitle().trim();
        String genre = request.getGenre().trim();
        String language = request.getLanguage().trim();
        String description = normalizeOptional(request.getDescription());

        boolean titleOrLanguageChanged = !movie.getTitle().equalsIgnoreCase(title)
                || !movie.getLanguage().equalsIgnoreCase(language);

        if (titleOrLanguageChanged
                && movieRepository.existsByTitleIgnoreCaseAndLanguageIgnoreCase(title, language)) {
            log.warn("Movie update failed - duplicate movie: title='{}', language='{}'", title, language);
            throw new ApiException(HttpStatus.CONFLICT, "Another movie already exists with this title and language");
        }

        movie.setTitle(title);
        movie.setGenre(genre);
        movie.setLanguage(language);
        movie.setDurationMinutes(request.getDurationMinutes());
        movie.setDescription(description);

        Movie updatedMovie = movieRepository.save(movie);
        log.info("Movie updated successfully with id: {}", updatedMovie.getId());

        return mapToResponse(updatedMovie);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = RedisConfig.MOVIE_CACHE, key = "#id"),
            @CacheEvict(value = RedisConfig.MOVIES_CACHE, allEntries = true)
    })
    public void deleteMovie(Long id) {
        Movie movie = findMovieOrThrow(id);
        movieRepository.delete(movie);
        log.info("Movie deleted successfully with id: {}", id);
    }

    private Movie findMovieOrThrow(Long id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Movie not found with id: " + id));
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private MovieResponse mapToResponse(Movie movie) {
        return MovieResponse.builder()
                .id(movie.getId())
                .title(movie.getTitle())
                .genre(movie.getGenre())
                .language(movie.getLanguage())
                .durationMinutes(movie.getDurationMinutes())
                .description(movie.getDescription())
                .createdAt(movie.getCreatedAt())
                .updatedAt(movie.getUpdatedAt())
                .build();
    }
}
