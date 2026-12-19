package com.lab.fleet.domain.model;

import java.math.BigDecimal;

/** A setpoint in °C, as a BigDecimal: no rounding error. The range and the 0.5 step come with US4. */
public record Temperature(BigDecimal value) {

    /** Setpoint of a device that has just entered the fleet. */
    public static final Temperature DEFAULT_SETPOINT = new Temperature(new BigDecimal("19.0"));
}
