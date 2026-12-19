package com.lab.fleet.domain.model;

import java.util.UUID;

/** The installation a device comes from: Fleet's own copy of the identifier, never Installation's class. */
public record InstallationId(UUID value) {}
