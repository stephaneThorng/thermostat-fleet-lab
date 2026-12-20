package com.lab.fleet.domain.model;

/**
 * One line of the device_summary read model (US6): what a customer's list of devices shows. Not an aggregate: it
 * holds no rule, it follows the Fleet events.
 */
public record DeviceSummary(
        DeviceId deviceId,
        CustomerId customerId,
        SerialNumber serialNumber,
        DeviceStatus status,
        Temperature setpoint) {}
