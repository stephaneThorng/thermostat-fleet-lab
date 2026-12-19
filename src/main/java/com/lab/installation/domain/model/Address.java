package com.lab.installation.domain.model;

public record Address(String street, String postalCode, String city) {

    public Address {
        if (street.isBlank()) {
            throw new IllegalArgumentException("Street cannot be null or blank");
        }
        if (!postalCode.matches("\\d{5}")) {
            throw new IllegalArgumentException("Postal Code cannot be null or blank and must be a 5-digit number");
        }
        if (city.isBlank()) {
            throw new IllegalArgumentException("City cannot be null or blank");
        }
    }
}
