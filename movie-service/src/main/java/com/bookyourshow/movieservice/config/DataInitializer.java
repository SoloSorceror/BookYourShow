package com.bookyourshow.movieservice.config;

import com.bookyourshow.movieservice.entity.Movie;
import com.bookyourshow.movieservice.entity.Show;
import com.bookyourshow.movieservice.entity.Theatre;
import com.bookyourshow.movieservice.repository.MovieRepository;
import com.bookyourshow.movieservice.repository.ShowRepository;
import com.bookyourshow.movieservice.repository.TheatreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;
    private final ShowRepository showRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (movieRepository.count() > 0 || theatreRepository.count() > 0 || showRepository.count() > 0) {
            log.info("Database already contains data. Skipping seed initialization.");
            return;
        }

        log.info("Seeding initial movies, theatres, and shows...");

        Movie interstellar = movieRepository.save(Movie.builder()
                .title("Interstellar")
                .genre("Sci-Fi")
                .language("English")
                .durationMinutes(169)
                .description("A team of explorers travel through a wormhole in space in an attempt to ensure humanity's survival.")
                .build());

        Movie kalki = movieRepository.save(Movie.builder()
                .title("Kalki 2898 AD")
                .genre("Action")
                .language("Hindi")
                .durationMinutes(181)
                .description("A futuristic sci-fi epic inspired by Hindu mythology set in a post-apocalyptic world.")
                .build());

        Movie inception = movieRepository.save(Movie.builder()
                .title("Inception")
                .genre("Sci-Fi")
                .language("English")
                .durationMinutes(148)
                .description("A thief who steals corporate secrets through dream-sharing technology is given the task of planting an idea.")
                .build());

        Theatre pvrOrion = theatreRepository.save(Theatre.builder()
                .name("PVR Orion")
                .city("Bengaluru")
                .address("Brigade Gateway, Dr. Rajkumar Road, Rajajinagar, Bengaluru")
                .build());

        Theatre inoxMantri = theatreRepository.save(Theatre.builder()
                .name("INOX Mantri Square")
                .city("Bengaluru")
                .address("Sampige Road, Malleswaram, Bengaluru")
                .build());

        Theatre pvrPalladium = theatreRepository.save(Theatre.builder()
                .name("PVR Phoenix Palladium")
                .city("Mumbai")
                .address("Senapati Bapat Marg, Lower Parel, Mumbai")
                .build());

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDate dayAfter = LocalDate.now().plusDays(2);

        List<Show> shows = List.of(
                Show.builder()
                        .movie(interstellar)
                        .theatre(pvrOrion)
                        .screenName("Screen 1")
                        .showTime(tomorrow.atTime(LocalTime.of(18, 0)))
                        .price(new BigDecimal("350.00"))
                        .totalSeats(120)
                        .build(),
                Show.builder()
                        .movie(interstellar)
                        .theatre(inoxMantri)
                        .screenName("IMAX")
                        .showTime(tomorrow.atTime(LocalTime.of(21, 0)))
                        .price(new BigDecimal("550.00"))
                        .totalSeats(200)
                        .build(),
                Show.builder()
                        .movie(kalki)
                        .theatre(pvrOrion)
                        .screenName("Screen 2")
                        .showTime(tomorrow.atTime(LocalTime.of(18, 0)))
                        .price(new BigDecimal("300.00"))
                        .totalSeats(100)
                        .build(),
                Show.builder()
                        .movie(kalki)
                        .theatre(pvrPalladium)
                        .screenName("Screen 1")
                        .showTime(tomorrow.atTime(LocalTime.of(20, 0)))
                        .price(new BigDecimal("400.00"))
                        .totalSeats(150)
                        .build(),
                Show.builder()
                        .movie(inception)
                        .theatre(pvrPalladium)
                        .screenName("Screen 2")
                        .showTime(dayAfter.atTime(LocalTime.of(19, 0)))
                        .price(new BigDecimal("380.00"))
                        .totalSeats(120)
                        .build()
        );

        showRepository.saveAll(shows);
        log.info("Seeded {} movies, {} theatres, and {} shows.", 3, 3, shows.size());
    }
}
