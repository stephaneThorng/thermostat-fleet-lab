package com.lab.fleet.adapter.in.messaging;

import com.lab.fleet.application.ActivateDeviceCommand;
import com.lab.fleet.application.ActivateDeviceUseCase;
import com.lab.fleet.domain.model.SerialNumberAlreadyInUse;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Activates the device of each completed installation (US3). The transaction covers the processed-message record and
 * the activation: a message is applied once, or not at all. A technical failure is retried, then the message goes to
 * the DLQ (FleetMessagingConfiguration); a message that can never succeed goes there at once. Logs carry the traceId
 * of the request that completed the installation.
 */
@Component
class InstallationCompletedListener {

    private static final Logger log = LoggerFactory.getLogger(InstallationCompletedListener.class);

    private final ActivateDeviceUseCase activateDevice;
    private final ProcessedMessages processedMessages;
    private final JsonMapper jsonMapper;

    InstallationCompletedListener(
            ActivateDeviceUseCase activateDevice, ProcessedMessages processedMessages, JsonMapper jsonMapper) {
        this.activateDevice = activateDevice;
        this.processedMessages = processedMessages;
        this.jsonMapper = jsonMapper;
    }

    @RabbitListener(queues = FleetMessagingConfiguration.INSTALLATION_COMPLETED_QUEUE)
    @Transactional
    void onInstallationCompleted(Message message) {
        UUID messageId = messageIdOf(message);
        ActivateDeviceCommand command = commandOf(message);
        if (!processedMessages.recordIfNew(messageId)) {
            log.atInfo().addKeyValue("messageId", messageId).log("message already processed, ignored");
            return;
        }
        try {
            activateDevice.handle(command);
        } catch (SerialNumberAlreadyInUse alreadyInUse) {
            log.atWarn()
                    .addKeyValue("messageId", messageId)
                    .addKeyValue("serialNumber", alreadyInUse.serialNumber().value())
                    .addKeyValue("installation.id", command.installationId().value())
                    .addKeyValue("reason", "serial-number-already-in-use")
                    .log("thermostat installed twice, message sent to the dead letter queue");
            throw new AmqpRejectAndDontRequeueException("business refusal: not retried", alreadyInUse);
        }
    }

    private static UUID messageIdOf(Message message) {
        String messageId = message.getMessageProperties().getMessageId();
        if (messageId == null) {
            throw unreadable("a message without messageId cannot be deduplicated", null);
        }
        try {
            return UUID.fromString(messageId);
        } catch (IllegalArgumentException invalid) {
            throw unreadable("messageId is not a UUID", invalid);
        }
    }

    private ActivateDeviceCommand commandOf(Message message) {
        try {
            return jsonMapper
                    .readValue(message.getBody(), InstallationCompletedMessage.class)
                    .toCommand();
        } catch (JacksonException | IllegalArgumentException invalid) {
            throw unreadable("unreadable InstallationCompleted: " + invalid.getMessage(), invalid);
        }
    }

    /** A malformed message fails the same way on every attempt: straight to the DLQ. */
    private static AmqpRejectAndDontRequeueException unreadable(String reason, @Nullable Throwable cause) {
        log.atWarn().addKeyValue("reason", "unreadable-message").log(reason);
        return new AmqpRejectAndDontRequeueException(reason, cause);
    }
}
