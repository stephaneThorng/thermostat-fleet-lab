package com.lab.fleet.application;

import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;

/** The status the gateway reported for one device. */
public record UpdateDeviceStatusCommand(DeviceId deviceId, DeviceStatus reportedStatus) {}
