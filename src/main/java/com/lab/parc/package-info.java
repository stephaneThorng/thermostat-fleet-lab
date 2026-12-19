/**
 * Bounded context Parc : pilote les thermostats en service. Ne réutilise aucune classe du contexte Installation.
 * Module Spring Modulith : ne dépend que de l'outbox partagée, jamais d'Installation.
 */
@NullMarked
@ApplicationModule(displayName = "Parc", allowedDependencies = "shared :: outbox")
package com.lab.parc;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
