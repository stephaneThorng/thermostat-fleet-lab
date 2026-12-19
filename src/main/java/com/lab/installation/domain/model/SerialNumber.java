package com.lab.installation.domain.model;

public record SerialNumber(String value) {

    public SerialNumber {
        if (!value.matches("VT-\\d{8}")) {
            throw new IllegalArgumentException("Serial number must be in the format VT-XXXXXXXX");
        }
    }
}
