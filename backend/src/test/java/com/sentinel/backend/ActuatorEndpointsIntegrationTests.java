package com.sentinel.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Exercises the actuator over real HTTP against an embedded server started on a
 * random free port, so the tests never conflict with a locally running instance.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
class ActuatorEndpointsIntegrationTests {

    @Autowired
    private RestTestClient client;

    @Test
    void healthEndpointReportsUp() {
        // Without an Accept header the actuator replies with its vendor media type
        // (application/vnd.spring-boot.actuator.v3+json); plain JSON clients ask for JSON.
        client.get().uri("/actuator/health")
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void healthEndpointHidesComponentsAndDetails() {
        client.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.components").doesNotExist()
                .jsonPath("$.details").doesNotExist();
    }

    @Test
    void discoveryPageListsOnlyHealthEndpoint() {
        client.get().uri("/actuator")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$._links.length()").isEqualTo(3)
                .jsonPath("$._links.self").exists()
                .jsonPath("$._links.health").exists()
                .jsonPath("$._links['health-path']").exists();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/actuator/env",
        "/actuator/configprops",
        "/actuator/beans",
        "/actuator/heapdump",
        "/actuator/threaddump",
        "/actuator/loggers",
        "/actuator/mappings",
        "/actuator/metrics",
        "/actuator/conditions",
        "/actuator/info",
        "/actuator/shutdown"
    })
    void nonHealthEndpointsAreNotExposed(String path) {
        client.get().uri(path)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void shutdownCannotBeTriggeredOverHttp() {
        // The shutdown endpoint only responds to POST, so check that verb explicitly.
        client.post().uri("/actuator/shutdown")
                .exchange()
                .expectStatus().isNotFound();
    }
}
