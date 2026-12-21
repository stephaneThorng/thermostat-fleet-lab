package com.lab;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

/** What Prometheus scrapes: HTTP latency per route as a histogram, and never an id in a tag. */
@IntegrationTest
class PrometheusEndpointTest {

    @LocalServerPort
    private int port;

    private RestClient http;

    @BeforeEach
    void createClient() {
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {})
                .build();
    }

    @Test
    void shouldPublishTheHttpLatencyAsAHistogramSoThatGrafanaComputesPercentiles() {
        http.get().uri("/devices/{id}", UUID.randomUUID()).retrieve().toBodilessEntity();

        assertThat(scrape()).contains("http_server_requests_seconds_bucket{");
    }

    @Test
    void shouldTagARequestWithItsRouteNotWithTheIdItCarries() {
        UUID id = UUID.randomUUID();
        http.get().uri("/devices/{id}", id).retrieve().toBodilessEntity();

        assertThat(scrape()).contains("uri=\"/devices/{id}\"").doesNotContain(id.toString());
    }

    private String scrape() {
        return http.get().uri("/actuator/prometheus").retrieve().body(String.class);
    }
}
