package com.lab.installation.domain.event;

import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;

/**
 * The installation is completed: the Fleet context creates the matching device.
 */
public record InstallationCompleted(
        InstallationId installationId, CustomerId customerId, SerialNumber serialNumber, Instant completedAt)
        implements InstallationEvent {}
