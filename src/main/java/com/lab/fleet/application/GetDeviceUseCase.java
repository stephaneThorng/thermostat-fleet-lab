package com.lab.fleet.application;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A device by its id: the address the other routes and internal systems use. */
@Service
public class GetDeviceUseCase {

    private final DeviceRepositoryPort deviceRepository;

    public GetDeviceUseCase(DeviceRepositoryPort deviceRepository) {
        this.deviceRepository = deviceRepository;
    }

    @Transactional(readOnly = true)
    public Device handle(DeviceId deviceId) {
        return deviceRepository.findById(deviceId).orElseThrow(() -> new DeviceNotFound(deviceId));
    }
}
