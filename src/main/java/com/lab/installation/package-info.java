/**
 * Installation bounded context: a technician schedules, then completes, the fitting of a thermostat at a customer's.
 * Spring Modulith module: depends only on the shared outbox, never on Fleet.
 */
@NullMarked
@ApplicationModule(displayName = "Installation", allowedDependencies = "shared :: outbox")
package com.lab.installation;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
