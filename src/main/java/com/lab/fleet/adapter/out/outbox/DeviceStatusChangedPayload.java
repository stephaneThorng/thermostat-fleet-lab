package com.lab.fleet.adapter.out.outbox;

import com.lab.fleet.domain.event.DeviceStatusChanged;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of DeviceStatusChanged: it only changes in a compatible way. */
record DeviceStatusChangedPayload(UUID deviceId, String previousStatus, String newStatus, Instant changedAt) {

    /** Event type and routing key: part of the contract, never derived from a class name that a rename would change. */
    static final String EVENT_TYPE = "DeviceStatusChanged";

    static DeviceStatusChangedPayload of(DeviceStatusChanged event) {
        return new DeviceStatusChangedPayload(
                event.deviceId().value(),
                event.previousStatus().name(),
                event.newStatus().name(),
                event.changedAt());
    }
}
