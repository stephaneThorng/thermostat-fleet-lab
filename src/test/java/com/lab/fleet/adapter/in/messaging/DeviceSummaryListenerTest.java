package com.lab.fleet.adapter.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.port.DeviceSummaryPort;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

/** The read model's listener against a real RabbitMQ: events out of order, and a malformed message. */
@IntegrationTest
class DeviceSummaryListenerTest {

    private static final Duration PROCESSING = Duration.ofSeconds(15);

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private DeviceSummaryPort summaries;

    /** Two instances relay the outbox: the setpoint change can overtake the activation, and must not be lost. */
    @Test
    void shouldApplyAChangeThatOvertookTheActivationOfItsDevice() {
        UUID deviceId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        publish(SetpointChangedMessage.EVENT_TYPE, """
                {"deviceId": "%s", "previousSetpoint": 19.0, "newSetpoint": 21.5,
                 "changedAt": "2026-12-22T18:00:10Z"}""".formatted(deviceId));

        publish(DeviceActivatedMessage.EVENT_TYPE, """
                {"deviceId": "%s", "serialNumber": "VT-00006666", "customerId": "%s", "status": "ONLINE",
                 "setpoint": 19.0, "activatedAt": "2026-12-22T18:00:00Z"}""".formatted(deviceId, customerId));

        List<DeviceSummary> devices = await().atMost(PROCESSING)
                .until(
                        () -> summaries.findByCustomer(new CustomerId(customerId)),
                        found -> !found.isEmpty()
                                && found.getFirst().setpoint().value().compareTo(new BigDecimal("21.5")) == 0);
        assertThat(devices).hasSize(1);
    }

    @Test
    void shouldSendAMalformedEventToTheDeadLetterQueue() {
        UUID messageId = UUID.randomUUID();

        publish(messageId, DeviceStatusChangedMessage.EVENT_TYPE, """
                {"deviceId": "%s", "previousStatus": "ONLINE", "newStatus": "SLEEPING",
                 "changedAt": "2026-12-22T18:00:00Z"}""".formatted(UUID.randomUUID()));

        Message deadLetter =
                await().atMost(PROCESSING).until(() -> receiveDeadLetter(messageId), message -> message != null);
        assertThat(new String(deadLetter.getBody(), StandardCharsets.UTF_8)).contains("SLEEPING");
    }

    private void publish(String eventType, String json) {
        publish(UUID.randomUUID(), eventType, json);
    }

    private void publish(UUID messageId, String eventType, String json) {
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setMessageId(messageId.toString())
                .setType(eventType)
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .build();
        rabbitTemplate.send(FleetMessagingConfiguration.EVENTS_EXCHANGE, eventType, message);
    }

    /** Other tests may leave messages in the DLQ: read until this test's message comes out. */
    private @Nullable Message receiveDeadLetter(UUID messageId) {
        Message message = rabbitTemplate.receive(DeviceSummaryMessagingConfiguration.DEVICE_SUMMARY_DLQ, 1_000);
        return message != null
                        && messageId
                                .toString()
                                .equals(message.getMessageProperties().getMessageId())
                ? message
                : null;
    }
}
