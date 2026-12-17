package com.sentinel.backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Provides a disposable PostgreSQL container for tests that load the application context.
 *
 * <p>{@link ServiceConnection} replaces the {@code spring.datasource.*} connection with the
 * container's own URL and credentials, so tests never touch the Compose development
 * database. The container publishes on a random free host port and is a Spring bean:
 * it starts with the test context, is shared by every test class that reuses that cached
 * context, and stops when the context closes. Testcontainers' Ryuk sidecar removes it if
 * the JVM exits abruptly.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** Same image tag as the {@code postgres} service in {@code compose.yaml}. */
    public static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18.7-trixie");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }
}
