package com.lab.fleet.domain.event;

import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.Temperature;
import java.time.Instant;

/** A command changed the setpoint of a device: feeds the device_summary read model (US6). */
public record SetpointChanged(
        DeviceId deviceId, Temperature previousSetpoint, Temperature newSetpoint, Instant changedAt)
        implements FleetEvent {}
