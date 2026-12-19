package com.lab.fleet.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** The adapter against a real MariaDB: round-trip translation and the unique serial number. */
@IntegrationTest
class JpaDeviceRepositoryTest {

    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");

    @Autowired
    private DeviceRepositoryPort repository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTheFleet() {
        jdbc.update("DELETE FROM device");
    }

    @Test
    void shouldFindASavedDeviceByItsSerialNumber() {
        Device device = activated(SERIAL_NUMBER);
        repository.save(device);

        Device found = repository.findBySerialNumber(SERIAL_NUMBER).orElseThrow();

        assertThat(found.id()).isEqualTo(device.id());
        assertThat(found.customerId()).isEqualTo(device.customerId());
        assertThat(found.installationId()).isEqualTo(device.installationId());
        assertThat(found.status()).isEqualTo(device.status());
        assertThat(found.setpoint()).isEqualTo(device.setpoint());
    }

    @Test
    void shouldSayWhetherASerialNumberIsInTheFleet() {
        repository.save(activated(SERIAL_NUMBER));

        assertThat(repository.existsBySerialNumber(SERIAL_NUMBER)).isTrue();
        assertThat(repository.existsBySerialNumber(new SerialNumber("VT-99999999")))
                .isFalse();
    }

    @Test
    void shouldRefuseASecondDeviceWithTheSameSerialNumber() {
        repository.save(activated(SERIAL_NUMBER));

        assertThatThrownBy(() -> repository.save(activated(SERIAL_NUMBER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Device activated(SerialNumber serialNumber) {
        return Device.activate(
                DeviceId.generate(),
                serialNumber,
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()));
    }
}
