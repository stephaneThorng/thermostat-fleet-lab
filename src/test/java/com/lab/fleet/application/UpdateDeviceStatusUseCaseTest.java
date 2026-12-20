package com.lab.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UpdateDeviceStatusUseCaseTest {

    private static final DeviceId ID = new DeviceId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final Instant NOW = Instant.parse("2026-12-22T18:00:00Z");

    private final InMemoryDeviceRepository repository = new InMemoryDeviceRepository();
    private final RecordingEventOutbox outbox = new RecordingEventOutbox();
    private final UpdateDeviceStatusUseCase useCase =
            new UpdateDeviceStatusUseCase(repository, outbox, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void shouldSaveTheNewStatusAndAppendTheChangeToTheOutbox() {
        repository.save(onlineDevice());

        boolean changed = useCase.handle(new UpdateDeviceStatusCommand(ID, DeviceStatus.OFFLINE));

        assertThat(changed).isTrue();
        assertThat(repository.findById(ID).orElseThrow().status()).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(outbox.events())
                .containsExactly(new DeviceStatusChanged(ID, DeviceStatus.ONLINE, DeviceStatus.OFFLINE, NOW));
    }

    @Test
    void shouldPublishNothingWhenTheStatusIsTheSame() {
        repository.save(onlineDevice());

        boolean changed = useCase.handle(new UpdateDeviceStatusCommand(ID, DeviceStatus.ONLINE));

        assertThat(changed).isFalse();
        assertThat(outbox.events()).isEmpty();
    }

    private static Device onlineDevice() {
        return Device.activate(
                ID,
                new SerialNumber("VT-00001234"),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()));
    }
}
