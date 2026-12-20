package com.lab.fleet.application;

import com.lab.fleet.domain.event.DeviceActivated;
import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.event.FleetEvent;
import com.lab.fleet.domain.event.SetpointChanged;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.port.DeviceSummaryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * US6, write side: applies one Fleet event to the device_summary read model, whatever the order the events arrive
 * in. The switch has no default branch: a new Fleet event does not compile until it says what it does to the view.
 */
@Service
public class UpdateDeviceSummaryUseCase {

    private final DeviceSummaryPort deviceSummaries;

    public UpdateDeviceSummaryUseCase(DeviceSummaryPort deviceSummaries) {
        this.deviceSummaries = deviceSummaries;
    }

    @Transactional
    public void handle(FleetEvent event) {
        switch (event) {
            case DeviceActivated activated ->
                deviceSummaries.add(
                        new DeviceSummary(
                                activated.deviceId(),
                                activated.customerId(),
                                activated.serialNumber(),
                                activated.status(),
                                activated.setpoint()),
                        activated.activatedAt());
            case SetpointChanged changed ->
                deviceSummaries.updateSetpoint(changed.deviceId(), changed.newSetpoint(), changed.changedAt());
            case DeviceStatusChanged changed ->
                deviceSummaries.updateStatus(changed.deviceId(), changed.newStatus(), changed.changedAt());
        }
    }
}
