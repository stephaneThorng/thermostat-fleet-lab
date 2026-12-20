package com.lab.fleet.domain.model;

import java.time.Instant;

/** Debounce: a command less than 30 s after the previous one on the same device is refused. */
public final class CommandTooSoon extends FleetRuleViolation {

    private final SerialNumber serialNumber;
    private final Instant nextCommandAllowedAt;

    public CommandTooSoon(SerialNumber serialNumber, Instant nextCommandAllowedAt) {
        super("device " + serialNumber.value() + " accepts its next command from " + nextCommandAllowedAt);
        this.serialNumber = serialNumber;
        this.nextCommandAllowedAt = nextCommandAllowedAt;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }

    public Instant nextCommandAllowedAt() {
        return nextCommandAllowedAt;
    }
}
