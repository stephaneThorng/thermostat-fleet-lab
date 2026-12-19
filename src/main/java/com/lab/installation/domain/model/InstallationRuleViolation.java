package com.lab.installation.domain.model;

/** A business rule of the Installation context was violated (ADR-0002). Translated to HTTP by an exhaustive switch. */
public abstract sealed class InstallationRuleViolation extends RuntimeException permits InvalidStatusTransition {

    protected InstallationRuleViolation(String message) {
        super(message);
    }
}
