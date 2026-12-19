package com.lab.fleet.application;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;

public record ActivateDeviceCommand(InstallationId installationId, SerialNumber serialNumber, CustomerId customerId) {}
