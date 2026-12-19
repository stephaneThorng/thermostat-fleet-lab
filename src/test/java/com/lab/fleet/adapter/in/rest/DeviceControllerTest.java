package com.lab.fleet.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** GET /devices/{serialNumber} through real HTTP calls, against MariaDB. */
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
    void shouldReturnTheDeviceOfASerialNumber() {
        Device device = Device.activate(
                DeviceId.generate(),
                new SerialNumber("VT-00001234"),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()));
        repository.save(device);

        ResponseEntity<String> response = get("/devices/VT-00001234");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = jsonMapper.readTree(response.getBody());
        assertThat(body.get("id").asString()).isEqualTo(device.id().value().toString());
        assertThat(body.get("installationId").asString())
                .isEqualTo(device.installationId().value().toString());
        assertThat(body.get("status").asString()).isEqualTo("ONLINE");
        assertThat(body.get("setpoint").decimalValue()).isEqualByComparingTo("19.0");
    }

    @Test
    void shouldAnswerNotFoundForAnUnknownSerialNumber() {
        ResponseEntity<String> response = get("/devices/VT-99999999");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(jsonMapper.readTree(response.getBody()).get("type").asString())
                .isEqualTo("/problems/device-not-found");
    }

    @Test
    void shouldAnswerBadRequestForAMalformedSerialNumber() {
        ResponseEntity<String> response = get("/devices/not-a-serial");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(jsonMapper.readTree(response.getBody()).get("type").asString())
                .isEqualTo("/problems/invalid-request");
    }

    private ResponseEntity<String> get(String path) {
        return http.get().uri(path).retrieve().toEntity(String.class);
    }
}
