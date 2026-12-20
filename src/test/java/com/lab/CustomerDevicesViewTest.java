package com.lab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.lab.shared.outbox.OutboxRelay;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Predicate;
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
 * US6 end to end: the customer's devices route reads a view that the Fleet events feed through the outbox and
 * RabbitMQ. It lags behind the device table by a relay run and a delivery: the test waits for it.
 */
@IntegrationTest
class CustomerDevicesViewTest {

    private static final Duration PROPAGATION = Duration.ofSeconds(15);
    private static final String SERIAL_NUMBER = "VT-00008881";

    @LocalServerPort
    private int port;

    @Autowired
    private OutboxRelay relay;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    private final String customerId = UUID.randomUUID().toString();
    private RestClient http;

    @BeforeEach
    void startFromAnEmptyOutboxAndFleet() {
        jdbc.update("UPDATE outbox_message SET published_at = CURRENT_TIMESTAMP(6) WHERE published_at IS NULL");
        jdbc.update("DELETE FROM device");
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {})
                .build();
    }

    @Test
    void shouldShowTheCustomersDevicesAndFollowTheirSetpoint() {
        completeAnInstallation();

        JsonNode view = awaitView(devices -> devices.size() == 1);
        JsonNode device = view.get("devices").get(0);
        assertThat(device.get("serialNumber").asString()).isEqualTo(SERIAL_NUMBER);
        assertThat(device.get("status").asString()).isEqualTo("ONLINE");
        assertThat(view.get("devicesByStatus").get("ONLINE").asLong()).isEqualTo(1);

        ResponseEntity<Void> changed = http.put()
                .uri("/devices/{id}/setpoint", device.get("deviceId").asString())
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"setpoint\": 21.5}")
                .retrieve()
                .toBodilessEntity();
        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        awaitView(devices -> devices.get(0).get("setpoint").asDouble() == 21.5);
    }

    /**
     * Runs the relay until the view matches: the first run publishes InstallationCompleted, the next ones the Fleet
     * events it causes.
     */
    private JsonNode awaitView(Predicate<JsonNode> devicesMatch) {
        return await().atMost(PROPAGATION)
                .until(
                        () -> {
                            relay.relayPendingBatch();
                            return customerDevices();
                        },
                        view -> devicesMatch.test(view.get("devices")));
    }

    private JsonNode customerDevices() {
        String body =
                http.get().uri("/customers/{id}/devices", customerId).retrieve().body(String.class);
        return jsonMapper.readTree(body);
    }

    private void completeAnInstallation() {
        String request = """
                {"customerId": "%s", "street": "12 rue des Lilas", "postalCode": "75011", "city": "Paris",
                 "serialNumber": "%s", "scheduledAt": "2026-12-22T09:00:00Z"}""".formatted(customerId, SERIAL_NUMBER);
        String scheduled = http.post()
                .uri("/installations")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(String.class);
        String installationId = jsonMapper.readTree(scheduled).get("id").asString();
        http.post()
                .uri("/installations/{id}/complete", installationId)
                .retrieve()
                .toBodilessEntity();
    }
}
