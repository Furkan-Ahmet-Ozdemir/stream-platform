package com.opcd.catalog.search;

import com.opcd.catalog.repository.MovieRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Profile("!test")
public class SearchIndexConsumer {

    private static final Logger log = LoggerFactory.getLogger(SearchIndexConsumer.class);

    private final SearchService searchService;
    private final MovieRepository movieRepository;

    public SearchIndexConsumer(SearchService searchService, MovieRepository movieRepository) {
        this.searchService = searchService;
        this.movieRepository = movieRepository;
    }

    @KafkaListener(topics = "movie.created", groupId = "catalog-search")
    public void handleMovieCreated(Map<String, Object> event) {
        Long movieId = ((Number) event.get("movieId")).longValue();
        log.info("Received movie.created event for movieId={}", movieId);
        movieRepository.findById(movieId).ifPresent(searchService::index);
    }

    @KafkaListener(topics = "movie.updated", groupId = "catalog-search")
    public void handleMovieUpdated(Map<String, Object> event) {
        Long movieId = ((Number) event.get("movieId")).longValue();
        log.info("Received movie.updated event for movieId={}", movieId);
        movieRepository.findById(movieId).ifPresent(searchService::index);
    }
}
