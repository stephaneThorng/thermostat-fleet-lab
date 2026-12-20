package com.lab.fleet.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A setpoint in °C, from 7 to 28 in 0.5 steps. A BigDecimal: 19.5 stays 19.5, without rounding error. */
public record Temperature(BigDecimal value) {

    // Declared before DEFAULT_SETPOINT: static fields are initialized in order, and its constructor reads them.
    public static final BigDecimal MIN_VALUE = new BigDecimal("7.0");
    public static final BigDecimal MAX_VALUE = new BigDecimal("28.0");
    public static final BigDecimal STEP = new BigDecimal("0.5");

    /** Setpoint of a device that has just entered the fleet. */
    public static final Temperature DEFAULT_SETPOINT = new Temperature(new BigDecimal("19.0"));

    public Temperature {
        if (value.compareTo(MIN_VALUE) < 0 || value.compareTo(MAX_VALUE) > 0) {
            throw new IllegalArgumentException(
                    "setpoint " + value + " is not between " + MIN_VALUE + " and " + MAX_VALUE + " °C");
        }
        if (value.remainder(STEP).signum() != 0) {
            throw new IllegalArgumentException("setpoint " + value + " is not a multiple of " + STEP + " °C");
        }
        // BigDecimal.equals compares the scale too: 21 and 21.0 must be the same setpoint.
        value = value.setScale(1, RoundingMode.UNNECESSARY);
    }
}
