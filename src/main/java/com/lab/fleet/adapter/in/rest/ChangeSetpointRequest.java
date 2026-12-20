package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.ChangeSetpointCommand;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.Temperature;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** Body of PUT /devices/{id}/setpoint. Nullable: the client may omit it, and toCommand rejects it (400). */
record ChangeSetpointRequest(@Nullable BigDecimal setpoint) {

    /** Parses once, at the boundary (PRAC-015): a setpoint out of range throws IllegalArgumentException. */
    ChangeSetpointCommand toCommand(DeviceId deviceId) {
        if (setpoint == null) {
            throw new IllegalArgumentException("setpoint is required");
        }
        return new ChangeSetpointCommand(deviceId, new Temperature(setpoint));
    }
}
