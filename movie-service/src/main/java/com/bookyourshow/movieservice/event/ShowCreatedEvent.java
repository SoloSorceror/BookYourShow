package com.bookyourshow.movieservice.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShowCreatedEvent {

    private Long showId;
    private Long movieId;
    private String movieTitle;
    private Long theatreId;
    private String theatreName;
    private String screenName;
    private LocalDateTime showTime;
    private BigDecimal price;
    private Integer totalSeats;
}
