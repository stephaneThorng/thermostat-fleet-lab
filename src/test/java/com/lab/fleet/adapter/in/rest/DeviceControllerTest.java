package com.lab.fleet.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET /devices/{id}, GET /devices/by-serial-number/{serialNumber} and PUT /devices/{id}/setpoint through real HTTP
 * calls, against MariaDB.
 */
@IntegrationTest
class DeviceControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private DeviceRepositoryPort repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private MeterRegistry registry;

    private RestClient http;

    @BeforeEach
    void emptyTheFleetAndCreateClient() {
        jdbc.update("DELETE FROM device");
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {})
                .build();
    }

    @Test
    void shouldReturnTheDeviceOfAnId() {
        Device device = saved(DeviceStatus.ONLINE);

        ResponseEntity<String> response = get("/devices/" + device.id().value());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = jsonMapper.readTree(response.getBody());
        assertThat(body.get("id").asString()).isEqualTo(device.id().value().toString());
        assertThat(body.get("installationId").asString())
                .isEqualTo(device.installationId().value().toString());
        assertThat(body.get("status").asString()).isEqualTo("ONLINE");
        assertThat(body.get("setpoint").decimalValue()).isEqualByComparingTo("19.0");
    }

    @Test
    void shouldAnswerNotFoundForAnUnknownId() {
        ResponseEntity<String> response = get("/devices/" + UUID.randomUUID());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(jsonMapper.readTree(response.getBody()).get("type").asString())
                .isEqualTo("/problems/device-not-found");
    }

    @Test
    void shouldAnswerBadRequestForAnIdThatIsNotAUuid() {
        ResponseEntity<String> response = get("/devices/VT-00001234");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(jsonMapper.readTree(response.getBody()).get("type").asString())
                .isEqualTo("/problems/invalid-request");
    }

    /** Support only has what is printed on the thermostat; the answer gives the id the other routes take. */
    @Test
    void shouldReturnTheDeviceOfASerialNumber() {
        Device device = saved(DeviceStatus.ONLINE);

        ResponseEntity<String> response =
                get("/devices/by-serial-number/" + device.serialNumber().value());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(jsonMapper.readTree(response.getBody()).get("id").asString())
                .isEqualTo(device.id().value().toString());
    }

    @Test
    void shouldAnswerNotFoundForAnUnknownSerialNumber() {
        ResponseEntity<String> response = get("/devices/by-serial-number/VT-99999999");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(jsonMapper.readTree(response.getBody()).get("type").asString())
                .isEqualTo("/problems/device-not-found");
    }

    @Test
    void shouldAnswerBadRequestForAMalformedSerialNumber() {
        ResponseEntity<String> response = get("/devices/by-serial-number/not-a-serial");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(jsonMapper.readTree(response.getBody()).get("type").asString())
                .isEqualTo("/problems/invalid-request");
    }

    @Test
    void shouldChangeTheSetpointAndRecordSetpointChangedInTheOutbox() {
        Device device = saved(DeviceStatus.ONLINE);

        ResponseEntity<String> response = putSetpoint(device, "21.5");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(repository.findById(device.id()).orElseThrow().setpoint().value())
                .isEqualByComparingTo("21.5");
        Map<String, Object> event = jdbc.queryForMap(
                "SELECT event_type, payload FROM outbox_message WHERE aggregate_id = ?",
                device.id().value().toString());
        assertThat(event.get("event_type")).isEqualTo("SetpointChanged");
        JsonNode payload = jsonMapper.readTree(event.get("payload").toString());
        assertThat(payload.get("previousSetpoint").decimalValue()).isEqualByComparingTo("19.0");
        assertThat(payload.get("newSetpoint").decimalValue()).isEqualByComparingTo("21.5");
    }

    @Test
    void shouldRefuseASecondCommandWithin30SecondsAndSayWhenToRetry() {
        Device device = saved(DeviceStatus.ONLINE);
        putSetpoint(device, "21.5");
        double refusedBefore = refusals("command-too-soon");

        ResponseEntity<String> response = putSetpoint(device, "20.0");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(typeOf(response)).isEqualTo("/problems/command-too-soon");
        assertThat(Long.parseLong(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)))
                .isBetween(1L, 30L);
        assertThat(refusals("command-too-soon")).isEqualTo(refusedBefore + 1);
    }

    @Test
    void shouldRefuseACommandOnAnOfflineDevice() {
        Device device = saved(DeviceStatus.OFFLINE);
        double refusedBefore = refusals("device-offline");

        ResponseEntity<String> response = putSetpoint(device, "21.5");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(typeOf(response)).isEqualTo("/problems/device-offline");
        assertThat(refusals("device-offline")).isEqualTo(refusedBefore + 1);
    }

    @Test
    void shouldRejectASetpointOutOfRange() {
        ResponseEntity<String> response = putSetpoint(saved(DeviceStatus.ONLINE), "28.5");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(typeOf(response)).isEqualTo("/problems/invalid-request");
    }

    @Test
    void shouldRejectACommandWithoutSetpoint() {
        ResponseEntity<String> response =
                put("/devices/" + saved(DeviceStatus.ONLINE).id().value() + "/setpoint", "{}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldAnswerNotFoundForACommandOnAnUnknownDevice() {
        ResponseEntity<String> response = put("/devices/" + UUID.randomUUID() + "/setpoint", "{\"setpoint\": 21.5}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(typeOf(response)).isEqualTo("/problems/device-not-found");
    }

    private Device saved(DeviceStatus status) {
        Device device = Device.restore(
                DeviceId.generate(),
                new SerialNumber("VT-00004321"),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()),
                status,
                new Temperature(new BigDecimal("19.0")),
                null);
        repository.save(device);
        return device;
    }

    private ResponseEntity<String> putSetpoint(Device device, String setpoint) {
        return put("/devices/" + device.id().value() + "/setpoint", "{\"setpoint\": " + setpoint + "}");
    }

    private ResponseEntity<String> put(String path, String json) {
        return http.put()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(json)
                .retrieve()
                .toEntity(String.class);
    }

    private String typeOf(ResponseEntity<String> response) {
        return jsonMapper.readTree(response.getBody()).get("type").asString();
    }

    private ResponseEntity<String> get(String path) {
        return http.get().uri(path).retrieve().toEntity(String.class);
    }

    /** The metric that tells in Grafana whether refusals are an isolated case or a general one. */
    private double refusals(String reason) {
        var counter = registry.find("lab.setpoint.commands.refused")
                .tag("reason", reason)
                .counter();
        return counter == null ? 0 : counter.count();
    }
}
