package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.domain.model.Device;
import java.math.BigDecimal;
import java.util.UUID;

/** JSON contract of GET /devices/{id} and GET /devices/by-serial-number/{serialNumber}: never the aggregate (ARCH-004). */
record DeviceResponse(
        UUID id, String serialNumber, UUID customerId, UUID installationId, String status, BigDecimal setpoint) {

    static DeviceResponse of(Device device) {
        return new DeviceResponse(
                device.id().value(),
                device.serialNumber().value(),
                device.customerId().value(),
                device.installationId().value(),
                device.status().name(),
                device.setpoint().value());
    }
}
