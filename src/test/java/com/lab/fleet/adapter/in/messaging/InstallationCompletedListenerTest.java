package com.lab.fleet.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;

/** US3 end to end: a message published on lab.events, consumed by the real listener, against MariaDB and RabbitMQ. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class InstallationCompletedListenerTest {

    private static final Duration PROCESSING = Duration.ofSeconds(10);
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private DeviceRepositoryPort devices;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTheFleet() {
        jdbc.update("DELETE FROM device");
    }

    @Test
    void shouldActivateTheDeviceOfACompletedInstallation() {
        publish(UUID.randomUUID(), installationCompleted("VT-00001234"));

        Device device = awaitDevice("VT-00001234");

        assertThat(device.status()).isEqualTo(DeviceStatus.ONLINE);
        assertThat(device.setpoint().value()).isEqualByComparingTo(new BigDecimal("19.0"));
    }

    @Test
    void shouldLogUnderTheTraceIdOfTheRequestThatCompletedTheInstallation(CapturedOutput output) {
        publish(UUID.randomUUID(), installationCompleted("VT-00001234"));

        awaitDevice("VT-00001234");

        await().atMost(PROCESSING)
                .untilAsserted(() -> assertThat(output.getOut()
                                .lines()
                                .filter(line -> line.contains("device activated") && line.contains("VT-00001234")))
                        .singleElement()
                        .asString()
                        .contains("\"traceId\":\"" + TRACE_ID + "\""));
    }

    @Test
    void shouldActivateOnceWhenTheSameMessageArrivesTwice() {
        UUID messageId = UUID.randomUUID();
        publish(messageId, installationCompleted("VT-00001234"));
        publish(messageId, installationCompleted("VT-00001234"));
        // One consumer handles the queue in order: once this later message is applied, both copies were handled.
        publish(UUID.randomUUID(), installationCompleted("VT-00005678"));

        awaitDevice("VT-00005678");

        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM device WHERE serial_number = 'VT-00001234'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void shouldSendAnInvalidMessageToTheDeadLetterQueueInsteadOfLooping() {
        UUID messageId = UUID.randomUUID();

        publish(messageId, "{\"installationId\": \"not-a-uuid\"}");

        Message deadLetter = awaitDeadLetter(messageId);
        assertThat(new String(deadLetter.getBody(), StandardCharsets.UTF_8)).contains("not-a-uuid");
    }

    @Test
    void shouldSendASecondInstallationOfTheSameThermostatToTheDeadLetterQueueWithoutRetrying(CapturedOutput output) {
        publish(UUID.randomUUID(), installationCompleted("VT-00001234"));
        awaitDevice("VT-00001234");
        UUID secondInstallation = UUID.randomUUID();

        publish(secondInstallation, installationCompleted("VT-00001234"));

        awaitDeadLetter(secondInstallation);
        // A business refusal fails the same way on every attempt: it is tried once, not three times.
        assertThat(output.getOut()
                        .lines()
                        .filter(line -> line.contains("thermostat installed twice")
                                && line.contains(secondInstallation.toString())))
                .hasSize(1);
    }

    private void publish(UUID messageId, String json) {
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setMessageId(messageId.toString())
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setHeader("traceparent", "00-" + TRACE_ID + "-00f067aa0ba902b7-01")
                .build();
        rabbitTemplate.send(
                FleetMessagingConfiguration.EVENTS_EXCHANGE, InstallationCompletedMessage.EVENT_TYPE, message);
    }

    private static String installationCompleted(String serialNumber) {
        return """
                {"installationId": "%s", "customerId": "%s", "serialNumber": "%s",
                 "completedAt": "2026-12-22T11:30:00Z"}""".formatted(UUID.randomUUID(), UUID.randomUUID(), serialNumber);
    }

    private Device awaitDevice(String serialNumber) {
        return await().atMost(PROCESSING)
                .until(() -> devices.findBySerialNumber(new SerialNumber(serialNumber)), Optional::isPresent)
                .orElseThrow();
    }

    /** Other tests may leave messages in the DLQ: read until this test's message comes out. */
    private Message awaitDeadLetter(UUID messageId) {
        return await().atMost(PROCESSING).until(() -> receiveDeadLetter(messageId), message -> message != null);
    }

    private @Nullable Message receiveDeadLetter(UUID messageId) {
        Message message = rabbitTemplate.receive(FleetMessagingConfiguration.INSTALLATION_COMPLETED_DLQ, 1_000);
        return message != null
                        && messageId
                                .toString()
                                .equals(message.getMessageProperties().getMessageId())
                ? message
                : null;
    }
}
