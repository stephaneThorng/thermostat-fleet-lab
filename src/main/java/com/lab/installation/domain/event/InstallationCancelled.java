package com.lab.installation.domain.event;

import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;

public record InstallationCancelled(
        InstallationId installationId, CustomerId customerId, SerialNumber serialNumber, Instant cancelledAt)
        implements InstallationEvent {}
