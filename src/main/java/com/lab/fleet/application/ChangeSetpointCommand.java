package com.lab.fleet.application;

import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.Temperature;

public record ChangeSetpointCommand(DeviceId deviceId, Temperature setpoint) {}
