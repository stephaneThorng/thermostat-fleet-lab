package com.lab.fleet.domain.event;

import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import java.time.Instant;

/** The gateway reported a device in another status than the one known: online again, or offline (US5). */
public record DeviceStatusChanged(
        DeviceId deviceId, DeviceStatus previousStatus, DeviceStatus newStatus, Instant changedAt)
        implements FleetEvent {}
