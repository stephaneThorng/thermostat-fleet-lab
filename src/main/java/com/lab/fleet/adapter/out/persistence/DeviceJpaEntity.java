package com.lab.fleet.adapter.out.persistence;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** Row of the device table: the JPA translation of the aggregate, which never leaves this adapter. */
@Entity
@Table(name = "device")
// Hibernate fills the fields by reflection right after the JPA constructor: they are never null once loaded.
@SuppressWarnings("NotNullFieldNotInitialized")
class DeviceJpaEntity {

    @Id
    private UUID id;

    private String serialNumber;
    private UUID customerId;
    private UUID installationId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private DeviceStatus status;

    private BigDecimal setpoint;

    /** Empty until the first command; read by the debounce on every instance (US4). */
    private @Nullable Instant lastCommandAt;

    /** Optimistic locking: of two transactions changing the same device, the second fails (US4). */
    @Version
    private @Nullable Long version;

    /** For JPA only. */
    protected DeviceJpaEntity() {}

    private DeviceJpaEntity(Device device) {
        this.id = device.id().value();
        this.serialNumber = device.serialNumber().value();
        this.customerId = device.customerId().value();
        this.installationId = device.installationId().value();
        this.status = device.status();
        this.setpoint = device.setpoint().value();
        this.lastCommandAt = device.lastCommandAt().orElse(null);
    }

    static DeviceJpaEntity from(Device device) {
        return new DeviceJpaEntity(device);
    }

    /** What changes during the life of a device: its status (US5), its setpoint and its last command (US4). */
    DeviceJpaEntity update(Device device) {
        this.status = device.status();
        this.setpoint = device.setpoint().value();
        this.lastCommandAt = device.lastCommandAt().orElse(null);
        return this;
    }

    Device toDomain() {
        return Device.restore(
                new DeviceId(id),
                new SerialNumber(serialNumber),
                new CustomerId(customerId),
                new InstallationId(installationId),
                status,
                new Temperature(setpoint),
                lastCommandAt);
    }
}
