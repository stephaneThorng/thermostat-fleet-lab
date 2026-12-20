package com.lab.fleet.adapter.in.messaging;

import com.lab.fleet.domain.event.DeviceActivated;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The read model's copy of the DeviceActivated contract. Fields are nullable: toEvent rejects a message lacking one. */
record DeviceActivatedMessage(
        @Nullable UUID deviceId,
        @Nullable String serialNumber,
        @Nullable UUID customerId,
        @Nullable String status,
        @Nullable BigDecimal setpoint,
        @Nullable Instant activatedAt) {

    static final String EVENT_TYPE = "DeviceActivated";

    /** Parses once, at the boundary (PRAC-015): an invalid message throws IllegalArgumentException. */
    DeviceActivated toEvent() {
        return new DeviceActivated(
                new DeviceId(Messages.required(deviceId, "deviceId")),
                new SerialNumber(Messages.required(serialNumber, "serialNumber")),
                new CustomerId(Messages.required(customerId, "customerId")),
                DeviceStatus.valueOf(Messages.required(status, "status")),
                new Temperature(Messages.required(setpoint, "setpoint")),
                Messages.required(activatedAt, "activatedAt"));
    }
}
