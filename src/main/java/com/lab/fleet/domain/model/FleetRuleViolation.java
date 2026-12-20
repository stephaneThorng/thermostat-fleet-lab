package com.lab.fleet.domain.model;

/** Every business rule of the Fleet context that can refuse: one closed hierarchy, mapped exhaustively (DOMN-004). */
public abstract sealed class FleetRuleViolation extends RuntimeException
        permits CommandTooSoon, DeviceOffline, SerialNumberAlreadyInUse {

    FleetRuleViolation(String message) {
        super(message);
    }
}
