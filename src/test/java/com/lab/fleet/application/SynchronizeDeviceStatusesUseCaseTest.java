package com.lab.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

class SynchronizeDeviceStatusesUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-22T18:00:00Z");
    private static final int BATCH_SIZE = 2;

    private final InMemoryDeviceRepository repository = new InMemoryDeviceRepository();
    private final RecordingEventOutbox outbox = new RecordingEventOutbox();
    private final FakeDeviceGateway gateway = new FakeDeviceGateway();
    private final SynchronizeDeviceStatusesUseCase useCase = new SynchronizeDeviceStatusesUseCase(
            repository, gateway, new UpdateDeviceStatusUseCase(repository, outbox, Clock.fixed(NOW, ZoneOffset.UTC)));

    @Test
    void shouldSaveTheStatusesThatChangedAndOnlyThose() {
        Device goesOffline = stored(1, DeviceStatus.ONLINE);
        Device staysOnline = stored(2, DeviceStatus.ONLINE);
        Device comesBack = stored(3, DeviceStatus.OFFLINE);
        gateway.reports(goesOffline.serialNumber(), DeviceStatus.OFFLINE);
        gateway.reports(comesBack.serialNumber(), DeviceStatus.ONLINE);

        StatusSynchronizationReport report = useCase.handle(BATCH_SIZE);

        assertThat(statusOf(goesOffline)).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(statusOf(staysOnline)).isEqualTo(DeviceStatus.ONLINE);
        assertThat(statusOf(comesBack)).isEqualTo(DeviceStatus.ONLINE);
        assertThat(outbox.events()).hasSize(2);
        assertThat(report).isEqualTo(new StatusSynchronizationReport(3, 2, 0, false));
    }

    /** Batches of 2 over 5 devices: 3 batches, the last one smaller, and every device asked once. */
    @Test
    void shouldGoThroughEveryBatchAndAskForEachDeviceOnce() {
        for (int number = 1; number <= 5; number++) {
            stored(number, DeviceStatus.ONLINE);
        }

        StatusSynchronizationReport report = useCase.handle(BATCH_SIZE);

        assertThat(gateway.asked()).hasSize(5).doesNotHaveDuplicates();
        assertThat(report.checked()).isEqualTo(5);
    }

    @Test
    void shouldKeepTheStatusOfADeviceWithoutAnswerAndGoOnWithTheOthers() {
        Device withoutAnswer = stored(1, DeviceStatus.ONLINE);
        Device goesOffline = stored(2, DeviceStatus.ONLINE);
        gateway.failsFor(withoutAnswer.serialNumber());
        gateway.reports(goesOffline.serialNumber(), DeviceStatus.OFFLINE);

        StatusSynchronizationReport report = useCase.handle(BATCH_SIZE);

        assertThat(statusOf(withoutAnswer)).isEqualTo(DeviceStatus.ONLINE);
        assertThat(statusOf(goesOffline)).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(report).isEqualTo(new StatusSynchronizationReport(2, 1, 1, false));
    }

    /** A setpoint command saved the device in the meantime: this one is skipped, the next run retries it. */
    @Test
    void shouldGoOnWhenADeviceWasChangedAtTheSameTime() {
        Device changedMeanwhile = stored(1, DeviceStatus.ONLINE);
        Device goesOffline = stored(2, DeviceStatus.ONLINE);
        gateway.reports(changedMeanwhile.serialNumber(), DeviceStatus.OFFLINE);
        gateway.reports(goesOffline.serialNumber(), DeviceStatus.OFFLINE);
        repository.failNextSaveOf(changedMeanwhile.id(), new OptimisticLockingFailureException("stale version"));

        StatusSynchronizationReport report = useCase.handle(BATCH_SIZE);

        assertThat(statusOf(goesOffline)).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(report).isEqualTo(new StatusSynchronizationReport(2, 1, 1, false));
    }

    @Test
    void shouldStopAtOnceWhenTheGatewayIsDown() {
        for (int number = 1; number <= 3; number++) {
            stored(number, DeviceStatus.ONLINE);
        }
        gateway.goesDown();

        StatusSynchronizationReport report = useCase.handle(BATCH_SIZE);

        assertThat(gateway.asked()).hasSize(1);
        assertThat(report.interrupted()).isTrue();
        assertThat(report.checked()).isZero();
        assertThat(outbox.events()).isEmpty();
    }

    @Test
    void shouldDoNothingWithoutDevices() {
        assertThat(useCase.handle(BATCH_SIZE)).isEqualTo(new StatusSynchronizationReport(0, 0, 0, false));
    }

    private Device stored(int number, DeviceStatus status) {
        Device device = Device.restore(
                new DeviceId(UUID.fromString("00000000-0000-0000-0000-%012d".formatted(number))),
                new SerialNumber("VT-%08d".formatted(number)),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()),
                status,
                Temperature.DEFAULT_SETPOINT,
                null);
        repository.save(device);
        return device;
    }

    private DeviceStatus statusOf(Device device) {
        return repository.findById(device.id()).orElseThrow().status();
    }
}
