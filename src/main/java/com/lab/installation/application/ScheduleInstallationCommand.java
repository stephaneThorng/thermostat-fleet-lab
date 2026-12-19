package com.lab.installation.application;

import com.lab.installation.domain.model.Address;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;

public record ScheduleInstallationCommand(
        CustomerId customerId, Address address, SerialNumber serialNumber, Instant scheduledAt) {}
