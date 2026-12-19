package com.lab.installation.domain.event;

/** Events published by the Installation context. */
public sealed interface InstallationEvent permits InstallationCancelled, InstallationCompleted {}
