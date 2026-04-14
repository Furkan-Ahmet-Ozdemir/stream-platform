package com.opcd.catalog.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    public static final String TOPIC_MOVIE_CREATED = "movie.created";
    public static final String TOPIC_MOVIE_UPDATED = "movie.updated";
    public static final String TOPIC_WATCH_STARTED = "user.watch.started";
    public static final String TOPIC_WATCH_PROGRESS = "user.watch.progress";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public EventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishMovieCreated(Long movieId, String title) {
        var event = Map.of(
                "type", "movie.created",
                "movieId", movieId,
                "title", title,
                "timestamp", System.currentTimeMillis()
        );
        kafkaTemplate.send(TOPIC_MOVIE_CREATED, movieId.toString(), event);
        log.info("Published movie.created event for movieId={}", movieId);
    }

    public void publishMovieUpdated(Long movieId, String title) {
        var event = Map.of(
                "type", "movie.updated",
                "movieId", movieId,
                "title", title,
                "timestamp", System.currentTimeMillis()
        );
        kafkaTemplate.send(TOPIC_MOVIE_UPDATED, movieId.toString(), event);
        log.info("Published movie.updated event for movieId={}", movieId);
    }

    public void publishWatchStarted(Long userId, Long movieId) {
        var event = Map.of(
                "type", "user.watch.started",
                "userId", userId,
                "movieId", movieId,
                "timestamp", System.currentTimeMillis()
        );
        kafkaTemplate.send(TOPIC_WATCH_STARTED, userId.toString(), event);
        log.debug("Published user.watch.started event userId={} movieId={}", userId, movieId);
    }
}
