package com.lab;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * The health endpoints as operations read them: the overall health names the component that is down, the readiness
 * that HAProxy checks depends on the instance only.
 */
@IntegrationTest
class HealthEndpointTest {

    @LocalServerPort
    private int port;

    @Test
    void shouldNameEachComponentInTheOverallHealthSoThatSupportSeesWhichOneIsDown() {
        JsonNode health = get("/actuator/health");

        assertThat(health.get("components").propertyNames()).contains("db", "rabbit", "readinessState");
    }

    @Test
    void shouldCheckOnlyTheInstanceItselfForReadinessSoThatAnOutageOfRabbitMqDoesNotEmptyTheLoadBalancer() {
        JsonNode readiness = get("/actuator/health/readiness");

        assertThat(readiness.get("components").propertyNames()).containsExactly("readinessState");
    }

    private JsonNode get(String path) {
        return RestClient.create("http://localhost:" + port)
                .get()
                .uri(path)
                .retrieve()
                .body(JsonNode.class);
    }
}
