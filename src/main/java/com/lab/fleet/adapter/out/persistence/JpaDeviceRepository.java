package com.lab.fleet.adapter.out.persistence;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Implements the domain port with Spring Data JPA, translating the aggregate to its entity and back. */
@Component
class JpaDeviceRepository implements DeviceRepositoryPort {

    private final SpringDataDeviceRepository devices;

    JpaDeviceRepository(SpringDataDeviceRepository devices) {
        this.devices = devices;
    }

    /** Flushed at once, as for installations: a conflict is raised here, before the use case logs its success. */
    @Override
    public void save(Device device) {
        DeviceJpaEntity entity = devices.findById(device.id().value())
                .map(existing -> existing.update(device))
                .orElseGet(() -> DeviceJpaEntity.from(device));
        devices.saveAndFlush(entity);
    }

    @Override
    public Optional<Device> findBySerialNumber(SerialNumber serialNumber) {
        return devices.findBySerialNumber(serialNumber.value()).map(DeviceJpaEntity::toDomain);
    }

    @Override
    public boolean existsBySerialNumber(SerialNumber serialNumber) {
        return devices.existsBySerialNumber(serialNumber.value());
    }
}
