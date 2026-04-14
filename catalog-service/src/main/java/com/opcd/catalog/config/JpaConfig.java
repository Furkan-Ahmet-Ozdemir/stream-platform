package com.opcd.catalog.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EntityScan(basePackages = {"com.opcd.catalog.entity", "com.opcd.common.entity"})
@EnableJpaRepositories(basePackages = {"com.opcd.catalog.repository", "com.opcd.common.repository"})
public class JpaConfig {
}
