package com.lab.installation.domain.model;

/** Une règle métier du contexte Installation a été violée (ADR-0002). Traduite en HTTP par un switch exhaustif. */
public abstract sealed class InstallationRuleViolation extends RuntimeException permits InvalidStatusTransition {

    protected InstallationRuleViolation(String message) {
        super(message);
    }
}
