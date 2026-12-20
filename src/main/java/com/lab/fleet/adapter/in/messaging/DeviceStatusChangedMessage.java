package com.lab.fleet.adapter.in.messaging;

import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The read model's copy of the DeviceStatusChanged contract. Fields are nullable: toEvent rejects a message lacking one. */
record DeviceStatusChangedMessage(
        @Nullable UUID deviceId,
        @Nullable String previousStatus,
        @Nullable String newStatus,
        @Nullable Instant changedAt) {

    static final String EVENT_TYPE = "DeviceStatusChanged";

    /** Parses once, at the boundary (PRAC-015): an invalid message throws IllegalArgumentException. */
    DeviceStatusChanged toEvent() {
        return new DeviceStatusChanged(
                new DeviceId(Messages.required(deviceId, "deviceId")),
                DeviceStatus.valueOf(Messages.required(previousStatus, "previousStatus")),
                DeviceStatus.valueOf(Messages.required(newStatus, "newStatus")),
                Messages.required(changedAt, "changedAt"));
    }
}
