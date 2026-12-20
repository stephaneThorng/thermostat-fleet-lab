package com.lab.fleet.adapter.in.messaging;

import com.lab.fleet.application.UpdateDeviceSummaryUseCase;
import com.lab.fleet.domain.event.FleetEvent;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Feeds the device_summary read model with the Fleet events (US6). No processed-message table here: every write of
 * the view can be applied twice, late or out of order without harm. A malformed message goes to the DLQ at once.
 */
@Component
class DeviceSummaryListener {

    private static final Logger log = LoggerFactory.getLogger(DeviceSummaryListener.class);

    private final UpdateDeviceSummaryUseCase updateDeviceSummary;
    private final JsonMapper jsonMapper;

    DeviceSummaryListener(UpdateDeviceSummaryUseCase updateDeviceSummary, JsonMapper jsonMapper) {
        this.updateDeviceSummary = updateDeviceSummary;
        this.jsonMapper = jsonMapper;
    }

    @RabbitListener(queues = DeviceSummaryMessagingConfiguration.DEVICE_SUMMARY_QUEUE)
    void onFleetEvent(Message message) {
        updateDeviceSummary.handle(eventOf(message));
    }

    /** The AMQP type is the event type: it says which contract the body follows. */
    private FleetEvent eventOf(Message message) {
        String eventType =
                Objects.requireNonNullElse(message.getMessageProperties().getType(), "none");
        try {
            return switch (eventType) {
                case DeviceActivatedMessage.EVENT_TYPE ->
                    jsonMapper
                            .readValue(message.getBody(), DeviceActivatedMessage.class)
                            .toEvent();
                case SetpointChangedMessage.EVENT_TYPE ->
                    jsonMapper
                            .readValue(message.getBody(), SetpointChangedMessage.class)
                            .toEvent();
                case DeviceStatusChangedMessage.EVENT_TYPE ->
                    jsonMapper
                            .readValue(message.getBody(), DeviceStatusChangedMessage.class)
                            .toEvent();
                default -> throw new IllegalArgumentException("unexpected event type " + eventType);
            };
        } catch (JacksonException | IllegalArgumentException invalid) {
            // A malformed message fails the same way on every attempt: straight to the DLQ.
            log.atWarn()
                    .addKeyValue("reason", "unreadable-message")
                    .addKeyValue("eventType", eventType)
                    .log("unreadable Fleet event, message sent to the dead letter queue: {}", invalid.getMessage());
            throw new AmqpRejectAndDontRequeueException("unreadable " + eventType, invalid);
        }
    }
}
