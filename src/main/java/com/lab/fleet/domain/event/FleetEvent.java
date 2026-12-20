package com.lab.fleet.domain.event;

/** Events published by the Fleet context. */
public sealed interface FleetEvent permits DeviceActivated, DeviceStatusChanged, SetpointChanged {}
