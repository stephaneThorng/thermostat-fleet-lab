package com.lab.installation.domain.model;

/** Forbidden status transition: only a SCHEDULED installation can be completed or cancelled. */
public final class InvalidStatusTransition extends InstallationRuleViolation {

    private final InstallationId installationId;
    private final InstallationStatus from;
    private final InstallationStatus to;

    public InvalidStatusTransition(InstallationId installationId, InstallationStatus from, InstallationStatus to) {
        super("Installation " + installationId.value() + " cannot go from " + from + " to " + to);
        this.installationId = installationId;
        this.from = from;
        this.to = to;
    }

    public InstallationId installationId() {
        return installationId;
    }

    public InstallationStatus from() {
        return from;
    }

    public InstallationStatus to() {
        return to;
    }
}
