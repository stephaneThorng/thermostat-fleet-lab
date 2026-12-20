package com.lab.fleet.application;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Repository fake. It stores a copy: a use case that forgets save() leaves nothing in memory, as a real database. */
final class InMemoryDeviceRepository implements DeviceRepositoryPort {

    private final Map<SerialNumber, Device> devices = new HashMap<>();

    @Override
    public void save(Device device) {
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
