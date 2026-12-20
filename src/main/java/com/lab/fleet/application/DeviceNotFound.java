package com.lab.fleet.application;

import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;

/** No device answers to this reference: a serial number (support lookup) or a device id (commands). */
public final class DeviceNotFound extends RuntimeException {

    private final String reference;

    public DeviceNotFound(SerialNumber serialNumber) {
        this(serialNumber.value());
    }

    public DeviceNotFound(DeviceId deviceId) {
        this(deviceId.value().toString());
    }

    private DeviceNotFound(String reference) {
        super("no device " + reference);
        this.reference = reference;
    }

    /** The serial number or the device id that was looked up, as given. */
    public String reference() {
        return reference;
    }
}
