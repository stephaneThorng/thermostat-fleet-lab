package com.lab.fleet.domain.port;

import com.lab.fleet.domain.model.SerialNumber;

/** The gateway gave no usable status for one device: the device keeps the status it had. */
public final class DeviceStatusUnavailable extends RuntimeException {

    private final SerialNumber serialNumber;

    public DeviceStatusUnavailable(SerialNumber serialNumber, Throwable cause) {
        super("no status from the gateway for " + serialNumber.value(), cause);
        this.serialNumber = serialNumber;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }
}
