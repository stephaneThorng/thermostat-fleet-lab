package com.lab.installation.domain.event;

import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;

/**
 * L'installation est terminée : le Parc crée l'appareil correspondant.
 */
public record InstallationCompleted(
        InstallationId installationId, CustomerId customerId, SerialNumber serialNumber, Instant completedAt)
        implements InstallationEvent {}
