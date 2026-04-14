package com.opcd.user.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    public static final String TOPIC_USER_REGISTERED = "user.registered";
    public static final String TOPIC_USER_LOGIN = "user.login";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public EventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishUserRegistered(Long userId, String email) {
        var event = Map.of(
                "type", "user.registered",
                "userId", userId,
                "email", email,
                "timestamp", System.currentTimeMillis()
        );
        kafkaTemplate.send(TOPIC_USER_REGISTERED, userId.toString(), event);
        log.info("Published user.registered event for userId={}", userId);
    }

    public void publishUserLogin(Long userId, String email) {
        var event = Map.of(
                "type", "user.login",
                "userId", userId,
                "email", email,
                "timestamp", System.currentTimeMillis()
        );
        kafkaTemplate.send(TOPIC_USER_LOGIN, userId.toString(), event);
        log.debug("Published user.login event for userId={}", userId);
    }
}
