package com.lab.fleet.domain.model;

/** Aggregate root of the Fleet context: a thermostat in service. Changes only through its business methods. */
public final class Device {

    private final DeviceId id;
    private final SerialNumber serialNumber;
    private final CustomerId customerId;
    private final InstallationId installationId;
    private DeviceStatus status;
    private Temperature setpoint;

    private Device(
            DeviceId id,
            SerialNumber serialNumber,
            CustomerId customerId,
            InstallationId installationId,
            DeviceStatus status,
            Temperature setpoint) {
        this.id = id;
        this.serialNumber = serialNumber;
        this.customerId = customerId;
        this.installationId = installationId;
        this.status = status;
        this.setpoint = setpoint;
    }

    /** A device enters the fleet once its installation is completed: reachable, with the default setpoint. */
    public static Device activate(
            DeviceId id, SerialNumber serialNumber, CustomerId customerId, InstallationId installationId) {
        return new Device(
                id, serialNumber, customerId, installationId, DeviceStatus.ONLINE, Temperature.DEFAULT_SETPOINT);
    }

    /** Rebuilds a stored device without applying the activation rules again. */
    public static Device restore(
            DeviceId id,
            SerialNumber serialNumber,
            CustomerId customerId,
            InstallationId installationId,
            DeviceStatus status,
            Temperature setpoint) {
        return new Device(id, serialNumber, customerId, installationId, status, setpoint);
    }

    public DeviceId id() {
        return id;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public InstallationId installationId() {
        return installationId;
    }

    public DeviceStatus status() {
        return status;
    }

    public Temperature setpoint() {
        return setpoint;
    }
}
