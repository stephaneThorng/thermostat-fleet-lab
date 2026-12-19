package com.lab.installation.domain.model;

import java.util.UUID;

public record InstallationId(UUID value) {

    public static InstallationId generate() {
        return new InstallationId(UUID.randomUUID());
    }
}
