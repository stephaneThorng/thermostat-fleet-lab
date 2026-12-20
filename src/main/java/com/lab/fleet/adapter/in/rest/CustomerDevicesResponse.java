package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.domain.model.DeviceSummary;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * JSON contract of GET /customers/{id}/devices: the customer's devices, each with its status. No count by status: the
 * caller computes it from the list.
 */
record CustomerDevicesResponse(UUID customerId, List<Device> devices) {

    record Device(UUID deviceId, String serialNumber, String status, BigDecimal setpoint) {

        static Device of(DeviceSummary summary) {
            return new Device(
                    summary.deviceId().value(),
                    summary.serialNumber().value(),
                    summary.status().name(),
                    summary.setpoint().value());
        }
    }

    static CustomerDevicesResponse of(UUID customerId, List<DeviceSummary> summaries) {
        return new CustomerDevicesResponse(
                customerId, summaries.stream().map(Device::of).toList());
    }
}
