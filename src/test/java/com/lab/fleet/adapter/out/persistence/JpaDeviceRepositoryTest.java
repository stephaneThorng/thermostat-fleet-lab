package com.lab.fleet.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** The adapter against a real MariaDB: round-trip translation and the unique serial number. */
@IntegrationTest
class JpaDeviceRepositoryTest {

    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final Temperature WARMER = new Temperature(new BigDecimal("21.5"));
    private static final Temperature COOLER = new Temperature(new BigDecimal("17.0"));
    private static final Instant NOW = Instant.parse("2026-12-22T18:00:00.123456Z");

    @Autowired
    private DeviceRepositoryPort repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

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

    @Test
    void shouldKeepTheSetpointAndTheTimeOfTheLastCommand() {
        Device device = activated(SERIAL_NUMBER);
        device.changeSetpoint(WARMER, NOW);
        repository.save(device);

        Device found = repository.findById(device.id()).orElseThrow();

        assertThat(found.setpoint()).isEqualTo(WARMER);
        assertThat(found.lastCommandAt()).contains(NOW);
    }

    /** Two instances change the same device at the same time: both pass the debounce, only one may write. */
    @Test
    void shouldRefuseToOverwriteAConcurrentCommandAsSoonAsItIsSaved() {
        Device device = activated(SERIAL_NUMBER);
        repository.save(device);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        TransactionTemplate concurrentTransaction = new TransactionTemplate(transactionManager);
        concurrentTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        transaction.executeWithoutResult(status -> {
            Device stale = repository.findById(device.id()).orElseThrow();
            concurrentTransaction.executeWithoutResult(concurrent -> {
                Device fresh = repository.findById(device.id()).orElseThrow();
                fresh.changeSetpoint(COOLER, NOW);
                repository.save(fresh);
            });
            stale.changeSetpoint(WARMER, NOW);

            assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);
            status.setRollbackOnly();
        });
        assertThat(repository.findById(device.id()).orElseThrow().setpoint()).isEqualTo(COOLER);
    }

    /** Random UUIDs, as in production: the batches follow the database's order and miss or repeat no device. */
    @Test
    void shouldGoThroughTheWholeFleetBatchByBatch() {
        List<Device> fleet = IntStream.rangeClosed(1, 5)
                .mapToObj(number -> activated(new SerialNumber("VT-%08d".formatted(number))))
                .toList();
        fleet.forEach(repository::save);

        List<DeviceId> read = new ArrayList<>();
        List<Device> batch = repository.findBatchAfter(null, 2);
        while (!batch.isEmpty()) {
            batch.forEach(device -> read.add(device.id()));
            batch = repository.findBatchAfter(batch.getLast().id(), 2);
        }

        assertThat(read)
                .hasSize(5)
                .containsExactlyInAnyOrderElementsOf(
                        fleet.stream().map(Device::id).toList());
    }

    private static Device activated(SerialNumber serialNumber) {
        return Device.activate(
                DeviceId.generate(),
                serialNumber,
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()));
    }
}
