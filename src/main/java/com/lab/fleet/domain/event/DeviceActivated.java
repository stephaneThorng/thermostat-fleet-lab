package com.lab.fleet.domain.event;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import java.time.Instant;

/** A device entered the fleet, with its whole initial state: what a read model needs to show it (US6). */
public record DeviceActivated(
        DeviceId deviceId,
        SerialNumber serialNumber,
        CustomerId customerId,
        DeviceStatus status,
        Temperature setpoint,
        Instant activatedAt)
        implements FleetEvent {

    /** Built from the device just activated: a factory creates the aggregate, so it cannot return its event. */
    public static DeviceActivated of(Device device, Instant activatedAt) {
        return new DeviceActivated(
                device.id(),
                device.serialNumber(),
                device.customerId(),
                device.status(),
                device.setpoint(),
                activatedAt);
    }
}
