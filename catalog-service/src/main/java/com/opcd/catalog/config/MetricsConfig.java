package com.opcd.catalog.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    @Bean
    public Counter movieCreationsCounter(MeterRegistry registry) {
        return Counter.builder("movie.creations.total")
                .description("Total movies created")
                .register(registry);
    }

    @Bean
    public Counter searchQueriesCounter(MeterRegistry registry) {
        return Counter.builder("search.queries.total")
                .description("Total search queries")
                .register(registry);
    }
}
