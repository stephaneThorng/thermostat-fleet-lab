package com.lab.fleet.application;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import com.lab.fleet.domain.port.DeviceSummaryPort;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Read model fake, honoring the port's contract: field by field, the most recent change wins. */
final class InMemoryDeviceSummaries implements DeviceSummaryPort {

    /** A line of the view: empty fields until an event brings them, as in the table. */
    private static final class Line {
        @Nullable
        CustomerId customerId;

        @Nullable
        SerialNumber serialNumber;

        @Nullable
        DeviceStatus status;

        @Nullable
        Instant statusChangedAt;

        @Nullable
        Temperature setpoint;

        @Nullable
        Instant setpointChangedAt;
    }

    private final Map<DeviceId, Line> lines = new HashMap<>();

    @Override
    public void add(DeviceSummary summary, Instant activatedAt) {
        Line line = lineOf(summary.deviceId());
        line.customerId = summary.customerId();
        line.serialNumber = summary.serialNumber();
        updateStatus(summary.deviceId(), summary.status(), activatedAt);
        updateSetpoint(summary.deviceId(), summary.setpoint(), activatedAt);
    }

    @Override
    public void updateStatus(DeviceId deviceId, DeviceStatus status, Instant changedAt) {
        Line line = lineOf(deviceId);
        if (line.statusChangedAt == null || line.statusChangedAt.isBefore(changedAt)) {
            line.status = status;
            line.statusChangedAt = changedAt;
        }
    }

    @Override
    public void updateSetpoint(DeviceId deviceId, Temperature setpoint, Instant changedAt) {
        Line line = lineOf(deviceId);
        if (line.setpointChangedAt == null || line.setpointChangedAt.isBefore(changedAt)) {
            line.setpoint = setpoint;
            line.setpointChangedAt = changedAt;
        }
    }

    @Override
    public List<DeviceSummary> findByCustomer(CustomerId customerId) {
        return lines.entrySet().stream()
                .filter(entry -> customerId.equals(entry.getValue().customerId))
                .map(entry -> new DeviceSummary(
                        entry.getKey(),
                        customerId,
                        Objects.requireNonNull(entry.getValue().serialNumber),
                        Objects.requireNonNull(entry.getValue().status),
                        Objects.requireNonNull(entry.getValue().setpoint)))
                .toList();
    }

    private Line lineOf(DeviceId deviceId) {
        return lines.computeIfAbsent(deviceId, id -> new Line());
    }
}
