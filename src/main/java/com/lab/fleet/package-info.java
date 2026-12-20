/**
 * Fleet bounded context: controls the thermostats in service. Reuses no class of the Installation context.
 * Spring Modulith module: depends only on the shared outbox and inbox, never on Installation.
 */
@NullMarked
@ApplicationModule(
        displayName = "Fleet",
        allowedDependencies = {"shared :: outbox", "shared :: inbox"})
package com.lab.fleet;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
