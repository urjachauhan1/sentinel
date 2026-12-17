package com.sentinel.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SentinelBackendApplicationTests {

    @Value("${spring.application.name}")
    private String applicationName;

    @Value("${server.address}")
    private InetAddress serverAddress;

    @Test
    void contextLoadsWithConfiguredApplicationName() {
        assertThat(applicationName).isEqualTo("sentinel-backend");
    }

    @Test
    void serverIsConfiguredToBindToLoopbackOnly() {
        assertThat(serverAddress.isLoopbackAddress()).isTrue();
    }
}
