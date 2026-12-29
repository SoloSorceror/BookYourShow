package com.bookyourshow.movieservice.service;

import com.bookyourshow.movieservice.config.RedisConfig;
import com.bookyourshow.movieservice.dto.TheatreRequest;
import com.bookyourshow.movieservice.dto.TheatreResponse;
import com.bookyourshow.movieservice.entity.Theatre;
import com.bookyourshow.movieservice.exception.ApiException;
import com.bookyourshow.movieservice.repository.TheatreRepository;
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
public class TheatreService {

    private final TheatreRepository theatreRepository;

    @Transactional
    @CacheEvict(value = RedisConfig.THEATRES_CACHE, allEntries = true)
    public TheatreResponse createTheatre(TheatreRequest request) {
        String name = request.getName().trim();
        String city = request.getCity().trim();
        String address = request.getAddress().trim();

        log.info("Creating theatre: name='{}', city='{}'", name, city);

        if (theatreRepository.existsByNameIgnoreCaseAndCityIgnoreCase(name, city)) {
            log.warn("Theatre creation failed - duplicate theatre: name='{}', city='{}'", name, city);
            throw new ApiException(HttpStatus.CONFLICT, "Theatre already exists with this name in this city");
        }

        Theatre theatre = Theatre.builder()
                .name(name)
                .city(city)
                .address(address)
                .build();

        Theatre savedTheatre = theatreRepository.save(theatre);
        log.info("Theatre created successfully with id: {}", savedTheatre.getId());

        return mapToResponse(savedTheatre);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = RedisConfig.THEATRES_CACHE, key = "(#city ?: '') + '|' + (#name ?: '')")
    public List<TheatreResponse> getTheatres(String city, String name) {
        return theatreRepository.searchTheatres(normalizeOptional(city), normalizeOptional(name))
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = RedisConfig.THEATRE_CACHE, key = "#id")
    public TheatreResponse getTheatreById(Long id) {
        return mapToResponse(findTheatreOrThrow(id));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = RedisConfig.THEATRE_CACHE, key = "#id"),
            @CacheEvict(value = RedisConfig.THEATRES_CACHE, allEntries = true),
            @CacheEvict(value = RedisConfig.SHOW_CACHE, allEntries = true),
            @CacheEvict(value = RedisConfig.SHOWS_CACHE, allEntries = true)
    })
    public TheatreResponse updateTheatre(Long id, TheatreRequest request) {
        Theatre theatre = findTheatreOrThrow(id);

        String name = request.getName().trim();
        String city = request.getCity().trim();
        String address = request.getAddress().trim();

        boolean nameOrCityChanged = !theatre.getName().equalsIgnoreCase(name)
                || !theatre.getCity().equalsIgnoreCase(city);

        if (nameOrCityChanged && theatreRepository.existsByNameIgnoreCaseAndCityIgnoreCase(name, city)) {
            log.warn("Theatre update failed - duplicate theatre: name='{}', city='{}'", name, city);
            throw new ApiException(HttpStatus.CONFLICT, "Another theatre already exists with this name in this city");
        }

        theatre.setName(name);
        theatre.setCity(city);
        theatre.setAddress(address);

        Theatre updatedTheatre = theatreRepository.save(theatre);
        log.info("Theatre updated successfully with id: {}", updatedTheatre.getId());

        return mapToResponse(updatedTheatre);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = RedisConfig.THEATRE_CACHE, key = "#id"),
            @CacheEvict(value = RedisConfig.THEATRES_CACHE, allEntries = true)
    })
    public void deleteTheatre(Long id) {
        Theatre theatre = findTheatreOrThrow(id);
        theatreRepository.delete(theatre);
        log.info("Theatre deleted successfully with id: {}", id);
    }

    private Theatre findTheatreOrThrow(Long id) {
        return theatreRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Theatre not found with id: " + id));
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private TheatreResponse mapToResponse(Theatre theatre) {
        return TheatreResponse.builder()
                .id(theatre.getId())
                .name(theatre.getName())
                .city(theatre.getCity())
                .address(theatre.getAddress())
                .createdAt(theatre.getCreatedAt())
                .updatedAt(theatre.getUpdatedAt())
                .build();
    }
}
