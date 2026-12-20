package com.lab.fleet.domain.model;

/** An offline device cannot receive a command: the gateway cannot reach it. */
public final class DeviceOffline extends FleetRuleViolation {

    private final SerialNumber serialNumber;

    public DeviceOffline(SerialNumber serialNumber) {
        super("device " + serialNumber.value() + " is offline and cannot receive a command");
        this.serialNumber = serialNumber;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }
}
