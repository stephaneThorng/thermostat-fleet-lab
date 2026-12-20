package com.lab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.lab.shared.outbox.OutboxRelay;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The contract between the two contexts, end to end: Installation publishes InstallationCompleted, Fleet receives it.
 * Each side holds its own copy of the event type and of the JSON; this test fails if the copies drift apart.
 */
@IntegrationTest
class InstallationToFleetTest {

    private static final String SERIAL_NUMBER = "VT-00007777";

    @LocalServerPort
    private int port;

    @Autowired
    private OutboxRelay relay;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    private RestClient http;

    @BeforeEach
    void startFromAnEmptyOutboxAndFleet() {
        // Messages left pending by other tests are not part of this scenario: the relay must publish only ours.
        jdbc.update("UPDATE outbox_message SET published_at = CURRENT_TIMESTAMP(6) WHERE published_at IS NULL");
        jdbc.update("DELETE FROM device");
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {})
                .build();
    }

    @Test
    void shouldActivateTheDeviceOnceItsInstallationIsCompleted() {
        String installationId = schedule();
        ResponseEntity<Void> completed = http.post()
                .uri("/installations/{id}/complete", installationId)
                .retrieve()
                .toBodilessEntity();
        assertThat(completed.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        relay.relayPendingBatch();

        JsonNode device =
                await().atMost(Duration.ofSeconds(10)).until(() -> getDevice(SERIAL_NUMBER), body -> body != null);
        assertThat(device.get("installationId").asString()).isEqualTo(installationId);
        assertThat(device.get("status").asString()).isEqualTo("ONLINE");
    }

    private String schedule() {
        String request = """
                {"customerId": "22222222-2222-2222-2222-222222222222", "street": "12 rue des Lilas",
                 "postalCode": "75011", "city": "Paris", "serialNumber": "%s",
                 "scheduledAt": "2026-12-22T09:00:00Z"}""".formatted(SERIAL_NUMBER);
        String response = http.post()
                .uri("/installations")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(String.class);
        return jsonMapper.readTree(response).get("id").asString();
    }

    private @Nullable JsonNode getDevice(String serialNumber) {
        ResponseEntity<String> response = http.get()
                .uri("/devices/by-serial-number/{serialNumber}", serialNumber)
                .retrieve()
                .toEntity(String.class);
        return response.getStatusCode() == HttpStatus.OK ? jsonMapper.readTree(response.getBody()) : null;
    }
}
