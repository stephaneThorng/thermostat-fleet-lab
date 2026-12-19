package com.lab.fleet.domain.model;

/** Whether the gateway can reach the device (US5); an offline device refuses commands (US4). */
public enum DeviceStatus {
    ONLINE,
    OFFLINE
}
