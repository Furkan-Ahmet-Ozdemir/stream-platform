package com.opcd.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {"com.opcd.user", "com.opcd.common"})
@EntityScan(basePackages = {"com.opcd.user.entity", "com.opcd.common.entity"})
@EnableJpaRepositories(basePackages = {"com.opcd.user.repository", "com.opcd.common.repository"})
@ConfigurationPropertiesScan
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
