package com.lab.installation.domain.event;

/** Événements publiés par le contexte Installation. */
public sealed interface InstallationEvent permits InstallationCancelled, InstallationCompleted {}
