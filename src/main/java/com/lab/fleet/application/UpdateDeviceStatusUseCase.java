package com.lab.fleet.application;

import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import com.lab.fleet.domain.port.EventOutboxPort;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * US5, for one device: the device decides whether the reported status is a change; if so, the status and its event
 * are written in one short transaction. Called by the synchronization, device by device.
 */
@Service
public class UpdateDeviceStatusUseCase {

    private static final Logger log = LoggerFactory.getLogger(UpdateDeviceStatusUseCase.class);

    private final DeviceRepositoryPort deviceRepository;
    private final EventOutboxPort eventOutbox;
    private final Clock clock;

    public UpdateDeviceStatusUseCase(DeviceRepositoryPort deviceRepository, EventOutboxPort eventOutbox, Clock clock) {
        this.deviceRepository = deviceRepository;
        this.eventOutbox = eventOutbox;
        this.clock = clock;
    }

    /**
     * Returns whether the status changed.
     *
     * @throws org.springframework.dao.OptimisticLockingFailureException when another transaction saved the device
     *     first, such as a setpoint command
     */
    @Transactional
    public boolean handle(UpdateDeviceStatusCommand command) {
        Device device =
                deviceRepository.findById(command.deviceId()).orElseThrow(() -> new DeviceNotFound(command.deviceId()));
        Optional<DeviceStatusChanged> statusChanged = device.updateStatus(command.reportedStatus(), clock.instant());
        statusChanged.ifPresent(change -> {
            deviceRepository.save(device);
            eventOutbox.append(change);
            log.atInfo()
                    .addKeyValue("device.id", device.id().value())
                    .addKeyValue("serialNumber", device.serialNumber().value())
                    .addKeyValue("status", change.newStatus())
                    .log("device status changed from {} to {}", change.previousStatus(), change.newStatus());
        });
        return statusChanged.isPresent();
    }
}
