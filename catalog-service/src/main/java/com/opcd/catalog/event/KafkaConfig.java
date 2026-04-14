package com.opcd.catalog.event;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@Profile("!test")
public class KafkaConfig {

    @Bean
    public NewTopic movieCreatedTopic() {
        return TopicBuilder.name(EventPublisher.TOPIC_MOVIE_CREATED)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic movieUpdatedTopic() {
        return TopicBuilder.name(EventPublisher.TOPIC_MOVIE_UPDATED)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic watchStartedTopic() {
        return TopicBuilder.name(EventPublisher.TOPIC_WATCH_STARTED)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
