package com.opcd.user.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    @Bean
    public Counter userRegistrationsCounter(MeterRegistry registry) {
        return Counter.builder("user.registrations.total")
                .description("Total user registrations")
                .register(registry);
    }

    @Bean
    public Counter userLoginsCounter(MeterRegistry registry) {
        return Counter.builder("user.logins.total")
                .description("Total user logins")
                .register(registry);
    }

    @Bean
    public Counter failedLoginsCounter(MeterRegistry registry) {
        return Counter.builder("user.logins.failed.total")
                .description("Total failed login attempts")
                .register(registry);
    }
}
