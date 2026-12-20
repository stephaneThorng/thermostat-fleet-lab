package com.lab.fleet.domain.port;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;
import java.util.Optional;

public interface DeviceRepositoryPort {

    void save(Device device);

    Optional<Device> findById(DeviceId id);

    Optional<Device> findBySerialNumber(SerialNumber serialNumber);

    boolean existsBySerialNumber(SerialNumber serialNumber);
}
