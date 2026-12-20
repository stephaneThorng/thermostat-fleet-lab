package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JSON contract of GET /customers/{id}/devices: the customer's devices, and how many are in each status (every
 * status listed, 0 included).
 */
record CustomerDevicesResponse(UUID customerId, Map<String, Long> devicesByStatus, List<Device> devices) {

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
        List<Device> devices = summaries.stream().map(Device::of).toList();
        return new CustomerDevicesResponse(customerId, countByStatus(summaries), devices);
    }

    /** Every status, in the order of the enum: a status without device is listed with 0. */
    private static Map<String, Long> countByStatus(List<DeviceSummary> summaries) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (DeviceStatus status : DeviceStatus.values()) {
            counts.put(status.name(), countIn(summaries, status));
        }
        return counts;
    }

    private static long countIn(List<DeviceSummary> summaries, DeviceStatus status) {
        return summaries.stream().filter(summary -> summary.status() == status).count();
    }
}
