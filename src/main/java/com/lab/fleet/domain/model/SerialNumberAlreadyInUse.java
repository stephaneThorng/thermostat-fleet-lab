package com.lab.fleet.domain.model;

/** A serial number enters the fleet only once: the same thermostat cannot be activated by a second installation. */
public final class SerialNumberAlreadyInUse extends FleetRuleViolation {

    private final SerialNumber serialNumber;

    public SerialNumberAlreadyInUse(SerialNumber serialNumber) {
        super("serial number " + serialNumber.value() + " is already in the fleet");
        this.serialNumber = serialNumber;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }
}
