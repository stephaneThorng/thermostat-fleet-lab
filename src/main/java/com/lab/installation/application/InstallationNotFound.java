package com.lab.installation.application;

import com.lab.installation.domain.model.InstallationId;

public final class InstallationNotFound extends RuntimeException {
    private final InstallationId installationId;

    public InstallationNotFound(InstallationId installationId) {
        super("Installation not found: " + installationId);
        this.installationId = installationId;
    }

    public InstallationId installationId() {
        return installationId;
    }
}
