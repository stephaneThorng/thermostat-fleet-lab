package com.lab.fleet.application;

import com.lab.fleet.domain.event.SetpointChanged;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import com.lab.fleet.domain.port.EventOutboxPort;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** US4: the device decides (offline, debounce); the setpoint and its event are written in one transaction. */
@Service
public class ChangeDeviceSetpointUseCase {

    private static final Logger log = LoggerFactory.getLogger(ChangeDeviceSetpointUseCase.class);

    private final DeviceRepositoryPort deviceRepository;
    private final EventOutboxPort eventOutbox;
    private final Clock clock;

    public ChangeDeviceSetpointUseCase(
            DeviceRepositoryPort deviceRepository, EventOutboxPort eventOutbox, Clock clock) {
        this.deviceRepository = deviceRepository;
        this.eventOutbox = eventOutbox;
        this.clock = clock;
    }

    @Transactional
    public void handle(ChangeDeviceSetpointCommand command) {
        Device device =
                deviceRepository.findById(command.deviceId()).orElseThrow(() -> new DeviceNotFound(command.deviceId()));
        SetpointChanged setpointChanged = device.changeSetpoint(command.setpoint(), clock.instant());
        deviceRepository.save(device);
        eventOutbox.append(setpointChanged);
        log.atInfo()
                .addKeyValue("device.id", device.id().value())
                .addKeyValue("serialNumber", device.serialNumber().value())
                .addKeyValue("setpoint", device.setpoint().value())
                .log(
                        "setpoint changed from {} to {}",
                        setpointChanged.previousSetpoint().value(),
                        device.setpoint().value());
    }
}
