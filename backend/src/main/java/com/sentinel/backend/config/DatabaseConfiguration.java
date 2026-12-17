package com.sentinel.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Database wiring that Spring Boot's auto-configuration does not provide. Connection,
 * pool, JPA, and Flyway settings themselves live in {@code application.yml}.
 */
@Configuration(proxyBeanMethods = false)
public class DatabaseConfiguration {

    // Static so the post-processor is registered before regular beans are created,
    // without forcing early initialization of this configuration class.
    @Bean
    static DatabasePasswordValidator databasePasswordValidator() {
        return new DatabasePasswordValidator();
    }
}
