package com.lab.fleet.adapter.out.outbox;

import com.lab.fleet.domain.event.DeviceActivated;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** JSON contract of DeviceActivated, read by the device_summary view (US6): it only changes in a compatible way. */
record DeviceActivatedPayload(
        UUID deviceId, String serialNumber, UUID customerId, String status, BigDecimal setpoint, Instant activatedAt) {

    /** Event type and routing key: part of the contract, never derived from a class name that a rename would change. */
    static final String EVENT_TYPE = "DeviceActivated";

    static DeviceActivatedPayload of(DeviceActivated event) {
        return new DeviceActivatedPayload(
                event.deviceId().value(),
                event.serialNumber().value(),
                event.customerId().value(),
                event.status().name(),
                event.setpoint().value(),
                event.activatedAt());
    }
}
