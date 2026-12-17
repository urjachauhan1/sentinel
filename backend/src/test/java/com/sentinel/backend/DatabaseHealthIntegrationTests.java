package com.sentinel.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Verifies that the aggregate health status follows database availability. This class
 * stops its database container, so it uses its own context (the distinct connection
 * timeout property prevents sharing a cached one) and discards it afterwards.
 * Requires Docker.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.hikari.connection-timeout=2000")
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@DirtiesContext
class DatabaseHealthIntegrationTests {

    @Autowired
    private RestTestClient client;

    @Autowired
    private PostgreSQLContainer postgres;

    @Test
    void healthReportsDownWithoutDetailsWhenDatabaseBecomesUnavailable() {
        client.get().uri("/actuator/health")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");

        postgres.stop();

        client.get().uri("/actuator/health")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody()
                .jsonPath("$.status").isEqualTo("DOWN")
                .jsonPath("$.components").doesNotExist()
                .jsonPath("$.details").doesNotExist();
    }
}
