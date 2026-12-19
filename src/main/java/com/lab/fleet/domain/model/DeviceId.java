package com.lab.fleet.domain.model;

import java.util.UUID;

public record DeviceId(UUID value) {
    public static DeviceId generate() {
        return new DeviceId(UUID.randomUUID());
    }
}
