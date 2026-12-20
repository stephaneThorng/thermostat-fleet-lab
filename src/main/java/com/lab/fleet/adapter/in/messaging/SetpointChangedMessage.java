package com.lab.fleet.adapter.in.messaging;

import com.lab.fleet.domain.event.SetpointChanged;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.Temperature;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The read model's copy of the SetpointChanged contract. Fields are nullable: toEvent rejects a message lacking one. */
record SetpointChangedMessage(
        @Nullable UUID deviceId,
        @Nullable BigDecimal previousSetpoint,
        @Nullable BigDecimal newSetpoint,
        @Nullable Instant changedAt) {

    static final String EVENT_TYPE = "SetpointChanged";

    /** Parses once, at the boundary (PRAC-015): an invalid message throws IllegalArgumentException. */
    SetpointChanged toEvent() {
        return new SetpointChanged(
                new DeviceId(Messages.required(deviceId, "deviceId")),
                new Temperature(Messages.required(previousSetpoint, "previousSetpoint")),
                new Temperature(Messages.required(newSetpoint, "newSetpoint")),
                Messages.required(changedAt, "changedAt"));
    }
}
