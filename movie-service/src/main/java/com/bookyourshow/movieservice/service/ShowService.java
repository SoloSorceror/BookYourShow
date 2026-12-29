package com.bookyourshow.movieservice.service;

import com.bookyourshow.movieservice.config.RedisConfig;
import com.bookyourshow.movieservice.dto.ShowRequest;
import com.bookyourshow.movieservice.dto.ShowResponse;
import com.bookyourshow.movieservice.entity.Movie;
import com.bookyourshow.movieservice.entity.Show;
import com.bookyourshow.movieservice.entity.Theatre;
import com.bookyourshow.movieservice.event.ShowCreatedEvent;
import com.bookyourshow.movieservice.exception.ApiException;
import com.bookyourshow.movieservice.repository.MovieRepository;
import com.bookyourshow.movieservice.repository.ShowRepository;
import com.bookyourshow.movieservice.repository.TheatreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ShowService {

    private static final String SHOW_CREATED_TOPIC = "show-created";

    private final ShowRepository showRepository;
    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Transactional
    @CacheEvict(value = RedisConfig.SHOWS_CACHE, allEntries = true)
    public ShowResponse createShow(ShowRequest request) {
        String screenName = request.getScreenName().trim();
        log.info("Creating show: movieId={}, theatreId={}, screen='{}', showTime={}",
                request.getMovieId(), request.getTheatreId(), screenName, request.getShowTime());

        Movie movie = findMovieOrThrow(request.getMovieId());
        Theatre theatre = findTheatreOrThrow(request.getTheatreId());

        if (showRepository.existsByTheatreIdAndScreenNameIgnoreCaseAndShowTime(
                theatre.getId(), screenName, request.getShowTime())) {
            log.warn("Show creation failed - slot conflict at theatreId={}, screen='{}', showTime={}",
                    theatre.getId(), screenName, request.getShowTime());
            throw new ApiException(HttpStatus.CONFLICT,
                    "A show is already scheduled at this theatre, screen, and time");
        }

        Show show = Show.builder()
                .movie(movie)
                .theatre(theatre)
                .screenName(screenName)
                .showTime(request.getShowTime())
                .price(request.getPrice())
                .totalSeats(request.getTotalSeats())
                .build();

        Show savedShow = showRepository.save(show);
        log.info("Show created successfully with id: {}", savedShow.getId());

        publishShowCreatedEventAfterCommit(savedShow);

        return mapToResponse(savedShow);
    }

    @Transactional(readOnly = true)
    @Cacheable(
            value = RedisConfig.SHOWS_CACHE,
            key = "(#movieId ?: '') + '|' + (#theatreId ?: '') + '|' + (#city ?: '')",
            condition = "!#upcomingOnly"
    )
    public List<ShowResponse> getShows(Long movieId, Long theatreId, String city, boolean upcomingOnly) {
        LocalDateTime after = upcomingOnly ? LocalDateTime.now() : null;
        return showRepository.searchShows(movieId, theatreId, normalizeOptional(city), after)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = RedisConfig.SHOW_CACHE, key = "#id")
    public ShowResponse getShowById(Long id) {
        return mapToResponse(findShowWithDetailsOrThrow(id));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = RedisConfig.SHOW_CACHE, key = "#id"),
            @CacheEvict(value = RedisConfig.SHOWS_CACHE, allEntries = true)
    })
    public ShowResponse updateShow(Long id, ShowRequest request) {
        Show show = findShowWithDetailsOrThrow(id);
        String screenName = request.getScreenName().trim();

        Movie movie = show.getMovie().getId().equals(request.getMovieId())
                ? show.getMovie()
                : findMovieOrThrow(request.getMovieId());

        Theatre theatre = show.getTheatre().getId().equals(request.getTheatreId())
                ? show.getTheatre()
                : findTheatreOrThrow(request.getTheatreId());

        boolean slotChanged = !show.getTheatre().getId().equals(theatre.getId())
                || !show.getScreenName().equalsIgnoreCase(screenName)
                || !show.getShowTime().equals(request.getShowTime());

        if (slotChanged && showRepository.existsByTheatreIdAndScreenNameIgnoreCaseAndShowTime(
                theatre.getId(), screenName, request.getShowTime())) {
            log.warn("Show update failed - slot conflict at theatreId={}, screen='{}', showTime={}",
                    theatre.getId(), screenName, request.getShowTime());
            throw new ApiException(HttpStatus.CONFLICT,
                    "Another show is already scheduled at this theatre, screen, and time");
        }

        show.setMovie(movie);
        show.setTheatre(theatre);
        show.setScreenName(screenName);
        show.setShowTime(request.getShowTime());
        show.setPrice(request.getPrice());
        show.setTotalSeats(request.getTotalSeats());

        Show updatedShow = showRepository.save(show);
        log.info("Show updated successfully with id: {}", updatedShow.getId());

        return mapToResponse(updatedShow);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = RedisConfig.SHOW_CACHE, key = "#id"),
            @CacheEvict(value = RedisConfig.SHOWS_CACHE, allEntries = true)
    })
    public void deleteShow(Long id) {
        Show show = showRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Show not found with id: " + id));
        showRepository.delete(show);
        log.info("Show deleted successfully with id: {}", id);
    }

    private Show findShowWithDetailsOrThrow(Long id) {
        return showRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Show not found with id: " + id));
    }

    private Movie findMovieOrThrow(Long movieId) {
        return movieRepository.findById(movieId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Movie not found with id: " + movieId));
    }

    private Theatre findTheatreOrThrow(Long theatreId) {
        return theatreRepository.findById(theatreId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Theatre not found with id: " + theatreId));
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ShowResponse mapToResponse(Show show) {
        return ShowResponse.builder()
                .id(show.getId())
                .movieId(show.getMovie().getId())
                .movieTitle(show.getMovie().getTitle())
                .theatreId(show.getTheatre().getId())
                .theatreName(show.getTheatre().getName())
                .city(show.getTheatre().getCity())
                .screenName(show.getScreenName())
                .showTime(show.getShowTime())
                .price(show.getPrice())
                .totalSeats(show.getTotalSeats())
                .createdAt(show.getCreatedAt())
                .updatedAt(show.getUpdatedAt())
                .build();
    }

    private void publishShowCreatedEventAfterCommit(Show show) {
        ShowCreatedEvent event = ShowCreatedEvent.builder()
                .showId(show.getId())
                .movieId(show.getMovie().getId())
                .movieTitle(show.getMovie().getTitle())
                .theatreId(show.getTheatre().getId())
                .theatreName(show.getTheatre().getName())
                .screenName(show.getScreenName())
                .showTime(show.getShowTime())
                .price(show.getPrice())
                .totalSeats(show.getTotalSeats())
                .build();

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendShowCreatedEvent(event);
                }
            });
        } else {
            sendShowCreatedEvent(event);
        }
    }

    private void sendShowCreatedEvent(ShowCreatedEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(SHOW_CREATED_TOPIC, String.valueOf(event.getShowId()), payload)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to publish ShowCreatedEvent for showId: {}", event.getShowId(), ex);
                        } else {
                            log.info("Published ShowCreatedEvent for showId: {} to topic: {}",
                                    event.getShowId(), SHOW_CREATED_TOPIC);
                        }
                    });
        } catch (Exception ex) {
            log.error("Error while sending ShowCreatedEvent for showId: {}", event.getShowId(), ex);
        }
    }
}
