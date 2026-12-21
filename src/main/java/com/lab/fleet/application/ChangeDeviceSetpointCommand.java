package com.lab.fleet.application;

import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.Temperature;

public record ChangeDeviceSetpointCommand(DeviceId deviceId, Temperature setpoint) {}
