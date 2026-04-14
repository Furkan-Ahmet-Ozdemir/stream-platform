package com.opcd.catalog.event;

import com.opcd.catalog.entity.MovieStatus;
import com.opcd.catalog.repository.MovieRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Component
public class VideoEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(VideoEventConsumer.class);

    private final MovieRepository movieRepository;

    public VideoEventConsumer(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    @KafkaListener(topics = "video.transcoded", groupId = "catalog-service")
    @Transactional
    public void handleVideoTranscoded(Map<String, Object> event) {
        String streamServiceId = String.valueOf(event.get("movieId"));
        log.info("Received video.transcoded event for streamServiceId={}", streamServiceId);

        movieRepository.findAll().stream()
                .filter(m -> streamServiceId.equals(m.getStreamServiceId()))
                .findFirst()
                .ifPresent(movie -> {
                    movie.setStatus(MovieStatus.PUBLISHED);
                    movieRepository.save(movie);
                    log.info("Movie {} status updated to PUBLISHED", movie.getId());
                });
    }

    @KafkaListener(topics = "video.failed", groupId = "catalog-service")
    @Transactional
    public void handleVideoFailed(Map<String, Object> event) {
        String streamServiceId = String.valueOf(event.get("movieId"));
        log.warn("Received video.failed event for streamServiceId={}", streamServiceId);

        movieRepository.findAll().stream()
                .filter(m -> streamServiceId.equals(m.getStreamServiceId()))
                .findFirst()
                .ifPresent(movie -> {
                    movie.setStatus(MovieStatus.DRAFT);
                    movieRepository.save(movie);
                    log.info("Movie {} status reverted to DRAFT due to transcode failure", movie.getId());
                });
    }
}
