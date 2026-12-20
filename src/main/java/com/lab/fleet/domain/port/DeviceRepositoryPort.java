package com.lab.fleet.domain.port;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface DeviceRepositoryPort {

    void save(Device device);

    Optional<Device> findById(DeviceId id);

    Optional<Device> findBySerialNumber(SerialNumber serialNumber);

    boolean existsBySerialNumber(SerialNumber serialNumber);

    /**
     * One batch of devices, ordered by id: the {@code size} first ones after {@code after}, or from the start when it
     * is null. The caller passes the last id of a batch to get the next one; a batch smaller than {@code size} is the
     * last one.
     */
    List<Device> findBatchAfter(@Nullable DeviceId after, int size);
}
