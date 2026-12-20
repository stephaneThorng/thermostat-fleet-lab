package com.lab.fleet.application;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Repository fake. It stores a copy: a use case that forgets save() leaves nothing in memory, as a real database. */
final class InMemoryDeviceRepository implements DeviceRepositoryPort {

    private final Map<SerialNumber, Device> devices = new HashMap<>();
    private final Map<DeviceId, RuntimeException> failingSaves = new HashMap<>();

    @Override
    public void save(Device device) {
        RuntimeException failure = failingSaves.remove(device.id());
        if (failure != null) {
            throw failure;
        }
        devices.put(device.serialNumber(), copyOf(device));
    }

    @Override
    public Optional<Device> findBySerialNumber(SerialNumber serialNumber) {
        return Optional.ofNullable(devices.get(serialNumber)).map(InMemoryDeviceRepository::copyOf);
    }

    @Override
    public Optional<Device> findById(DeviceId id) {
        return devices.values().stream()
                .filter(device -> device.id().equals(id))
                .findFirst()
                .map(InMemoryDeviceRepository::copyOf);
    }

    @Override
    public boolean existsBySerialNumber(SerialNumber serialNumber) {
        return devices.containsKey(serialNumber);
    }

    @Override
    public List<Device> findBatchAfter(@Nullable DeviceId after, int size) {
        return devices.values().stream()
                .filter(device -> after == null || device.id().value().compareTo(after.value()) > 0)
                .sorted(Comparator.comparing(device -> device.id().value()))
                .limit(size)
                .map(InMemoryDeviceRepository::copyOf)
                .toList();
    }

    /** The next save of this device fails, as when another transaction changed it first. */
    void failNextSaveOf(DeviceId id, RuntimeException failure) {
        failingSaves.put(id, failure);
    }

    int count() {
        return devices.size();
    }

    private static Device copyOf(Device device) {
        return Device.restore(
                device.id(),
                device.serialNumber(),
                device.customerId(),
                device.installationId(),
                device.status(),
                device.setpoint(),
                device.lastCommandAt().orElse(null));
    }
}
