package com.lab.fleet.adapter.out.persistence;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/** Implements the domain port with Spring Data JPA, translating the aggregate to its entity and back. */
@Component
class JpaDeviceRepository implements DeviceRepositoryPort {

    private final SpringDataDeviceRepository devices;

    JpaDeviceRepository(SpringDataDeviceRepository devices) {
        this.devices = devices;
    }

    /**
     * In the use case transaction, the entity is the one loaded by findById: its version is checked on write, so of two
     * concurrent commands the second fails instead of overwriting the first. Flushed at once, as for installations: the
     * conflict is raised here, before the use case logs its success.
     */
    @Override
    public void save(Device device) {
        DeviceJpaEntity entity = devices.findById(device.id().value())
                .map(existing -> existing.update(device))
                .orElseGet(() -> DeviceJpaEntity.from(device));
        devices.saveAndFlush(entity);
    }

    @Override
    public Optional<Device> findById(DeviceId id) {
        return devices.findById(id.value()).map(DeviceJpaEntity::toDomain);
    }

    @Override
    public Optional<Device> findBySerialNumber(SerialNumber serialNumber) {
        return devices.findBySerialNumber(serialNumber.value()).map(DeviceJpaEntity::toDomain);
    }

    @Override
    public boolean existsBySerialNumber(SerialNumber serialNumber) {
        return devices.existsBySerialNumber(serialNumber.value());
    }

    @Override
    public List<Device> findBatchAfter(@Nullable DeviceId after, int size) {
        List<DeviceJpaEntity> batch = after == null
                ? devices.findByOrderByIdAsc(Limit.of(size))
                : devices.findByIdGreaterThanOrderByIdAsc(after.value(), Limit.of(size));
        return batch.stream().map(DeviceJpaEntity::toDomain).toList();
    }
}
