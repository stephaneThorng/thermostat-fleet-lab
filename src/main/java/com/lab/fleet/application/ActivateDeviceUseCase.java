package com.lab.fleet.application;

import com.lab.fleet.domain.event.DeviceActivated;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumberAlreadyInUse;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import com.lab.fleet.domain.port.EventOutboxPort;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivateDeviceUseCase {

    private static final Logger log = LoggerFactory.getLogger(ActivateDeviceUseCase.class);

    private final DeviceRepositoryPort deviceRepository;
    private final EventOutboxPort eventOutbox;
    private final Clock clock;

    public ActivateDeviceUseCase(DeviceRepositoryPort deviceRepository, EventOutboxPort eventOutbox, Clock clock) {
        this.deviceRepository = deviceRepository;
        this.eventOutbox = eventOutbox;
        this.clock = clock;
    }

    /**
     * A uniqueness rule spans every device, so no single aggregate can check it: the use case does, and the unique
     * constraint on serial_number guards against two activations at the same time.
     */
    @Transactional
    public void handle(ActivateDeviceCommand command) {
        if (deviceRepository.existsBySerialNumber(command.serialNumber())) {
            throw new SerialNumberAlreadyInUse(command.serialNumber());
        }
        Device device = Device.activate(
                DeviceId.generate(), command.serialNumber(), command.customerId(), command.installationId());
        deviceRepository.save(device);
        eventOutbox.append(DeviceActivated.of(device, clock.instant()));
        log.atInfo()
                .addKeyValue("device.id", device.id().value())
                .addKeyValue("serialNumber", device.serialNumber().value())
                .addKeyValue("installation.id", device.installationId().value())
                .addKeyValue("customer.id", device.customerId().value())
                .log("device activated");
    }
}
