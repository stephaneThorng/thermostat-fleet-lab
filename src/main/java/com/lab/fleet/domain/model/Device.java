package com.lab.fleet.domain.model;

import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.event.SetpointChanged;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Aggregate root of the Fleet context: a thermostat in service. Changes only through its business methods. */
public final class Device {

    /** At most one command every 30 s per device, whichever instance receives it: the date is stored with it. */
    public static final Duration DEBOUNCE = Duration.ofSeconds(30);

    private final DeviceId id;
    private final SerialNumber serialNumber;
    private final CustomerId customerId;
    private final InstallationId installationId;
    private DeviceStatus status;
    private Temperature setpoint;
    private @Nullable Instant lastCommandAt;

    private Device(
            DeviceId id,
            SerialNumber serialNumber,
            CustomerId customerId,
            InstallationId installationId,
            DeviceStatus status,
            Temperature setpoint,
            @Nullable Instant lastCommandAt) {
        this.id = id;
        this.serialNumber = serialNumber;
        this.customerId = customerId;
        this.installationId = installationId;
        this.status = status;
        this.setpoint = setpoint;
        this.lastCommandAt = lastCommandAt;
    }

    /** A device enters the fleet once its installation is completed: reachable, with the default setpoint. */
    public static Device activate(
            DeviceId id, SerialNumber serialNumber, CustomerId customerId, InstallationId installationId) {
        return new Device(
                id, serialNumber, customerId, installationId, DeviceStatus.ONLINE, Temperature.DEFAULT_SETPOINT, null);
    }

    /** Rebuilds a stored device without applying the activation rules again. */
    public static Device restore(
            DeviceId id,
            SerialNumber serialNumber,
            CustomerId customerId,
            InstallationId installationId,
            DeviceStatus status,
            Temperature setpoint,
            @Nullable Instant lastCommandAt) {
        return new Device(id, serialNumber, customerId, installationId, status, setpoint, lastCommandAt);
    }

    /**
     * Applies a setpoint command received at {@code now}. An offline device cannot receive it; a command less than
     * 30 s after the previous accepted one is refused, and the refusal does not move the date. The same setpoint as
     * the current one is still a command, sent to the thermostat.
     */
    public SetpointChanged changeSetpoint(Temperature newSetpoint, Instant now) {
        if (status == DeviceStatus.OFFLINE) {
            throw new DeviceOffline(serialNumber);
        }
        if (lastCommandAt != null) {
            Instant nextCommandAllowedAt = lastCommandAt.plus(DEBOUNCE);
            if (now.isBefore(nextCommandAllowedAt)) {
                throw new CommandTooSoon(serialNumber, nextCommandAllowedAt);
            }
        }
        Temperature previousSetpoint = setpoint;
        setpoint = newSetpoint;
        lastCommandAt = now;
        return new SetpointChanged(id, previousSetpoint, newSetpoint, now);
    }

    /**
     * Applies the status the gateway reports at {@code now} (US5). Returns the change, or nothing when the device was
     * already in that status: the synchronization asks every minute, and only a change is an event.
     */
    public Optional<DeviceStatusChanged> updateStatus(DeviceStatus reportedStatus, Instant now) {
        if (reportedStatus == status) {
            return Optional.empty();
        }
        DeviceStatus previousStatus = status;
        status = reportedStatus;
        return Optional.of(new DeviceStatusChanged(id, previousStatus, reportedStatus, now));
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

    /** Empty until the first accepted command. */
    public Optional<Instant> lastCommandAt() {
        return Optional.ofNullable(lastCommandAt);
    }
}
