package com.lab.fleet.application;

import com.lab.fleet.domain.model.SerialNumber;

public final class DeviceNotFound extends RuntimeException {

    private final SerialNumber serialNumber;

    public DeviceNotFound(SerialNumber serialNumber) {
        super("no device with serial number " + serialNumber.value());
        this.serialNumber = serialNumber;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }
}
