/**
 * Bounded context Installation : un technicien planifie puis termine la pose d'un thermostat chez un client.
 * Module Spring Modulith : ne dépend que de l'outbox partagée, jamais du Parc.
 */
@NullMarked
@ApplicationModule(displayName = "Installation", allowedDependencies = "shared :: outbox")
package com.lab.installation;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
