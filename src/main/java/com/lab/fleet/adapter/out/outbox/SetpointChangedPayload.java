package com.lab.fleet.adapter.out.outbox;

import com.lab.fleet.domain.event.SetpointChanged;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of SetpointChanged, read by the device_summary view (US6): it only changes in a compatible way. */
record SetpointChangedPayload(UUID deviceId, BigDecimal previousSetpoint, BigDecimal newSetpoint, Instant changedAt) {

    /** Event type and routing key: part of the contract, never derived from a class name that a rename would change. */
    static final String EVENT_TYPE = "SetpointChanged";

    static SetpointChangedPayload of(SetpointChanged event) {
        return new SetpointChangedPayload(
                event.deviceId().value(),
                event.previousSetpoint().value(),
                event.newSetpoint().value(),
                event.changedAt());
    }
}
