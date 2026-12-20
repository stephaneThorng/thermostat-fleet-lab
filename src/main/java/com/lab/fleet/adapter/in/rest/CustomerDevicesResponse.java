package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JSON contract of GET /customers/{id}/devices: the customer's devices, and how many are in each status (every
 * status listed, 0 included).
 */
record CustomerDevicesResponse(UUID customerId, Map<String, Long> devicesByStatus, List<Device> devices) {

    record Device(UUID deviceId, String serialNumber, String status, BigDecimal setpoint) {}

    static CustomerDevicesResponse of(UUID customerId, List<DeviceSummary> summaries) {
        Map<String, Long> devicesByStatus = Arrays.stream(DeviceStatus.values())
                .collect(Collectors.toMap(
                        DeviceStatus::name,
                        status -> summaries.stream()
                                .filter(summary -> summary.status() == status)
                                .count(),
                        (first, second) -> first,
                        LinkedHashMap::new));
        List<Device> devices = summaries.stream()
                .map(summary -> new Device(
                        summary.deviceId().value(),
                        summary.serialNumber().value(),
                        summary.status().name(),
                        summary.setpoint().value()))
                .toList();
        return new CustomerDevicesResponse(customerId, devicesByStatus, devices);
    }
}
