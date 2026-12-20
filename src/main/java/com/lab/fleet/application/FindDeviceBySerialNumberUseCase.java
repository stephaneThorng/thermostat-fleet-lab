package com.lab.fleet.application;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Support looks a device up by what is printed on it: its serial number. */
@Service
public class FindDeviceBySerialNumberUseCase {

    private final DeviceRepositoryPort deviceRepository;

    public FindDeviceBySerialNumberUseCase(DeviceRepositoryPort deviceRepository) {
        this.deviceRepository = deviceRepository;
    }

    @Transactional(readOnly = true)
    public Device handle(SerialNumber serialNumber) {
        return deviceRepository.findBySerialNumber(serialNumber).orElseThrow(() -> new DeviceNotFound(serialNumber));
    }
}
