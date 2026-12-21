package com.lab.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.fleet.domain.event.SetpointChanged;
import com.lab.fleet.domain.model.CommandTooSoon;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceOffline;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChangeDeviceSetpointUseCaseTest {

    private static final DeviceId ID = new DeviceId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final Temperature DEFAULT = new Temperature(new BigDecimal("19.0"));
    private static final Temperature WARMER = new Temperature(new BigDecimal("21.5"));
    private static final Instant NOW = Instant.parse("2026-12-22T18:00:00Z");

    private final InMemoryDeviceRepository repository = new InMemoryDeviceRepository();
    private final RecordingEventOutbox outbox = new RecordingEventOutbox();
    private final ChangeDeviceSetpointUseCase useCase = useCaseAt(NOW);

    @Test
    void shouldSaveTheNewSetpointWithTheTimeOfTheCommandFromTheClock() {
        repository.save(deviceIn(DeviceStatus.ONLINE));

        useCase.handle(new ChangeDeviceSetpointCommand(ID, WARMER));

        Device saved = repository.findById(ID).orElseThrow();
        assertThat(saved.setpoint()).isEqualTo(WARMER);
        assertThat(saved.lastCommandAt()).contains(NOW);
    }

    @Test
    void shouldAppendSetpointChangedToTheOutbox() {
        repository.save(deviceIn(DeviceStatus.ONLINE));

        useCase.handle(new ChangeDeviceSetpointCommand(ID, WARMER));

        assertThat(outbox.events()).containsExactly(new SetpointChanged(ID, DEFAULT, WARMER, NOW));
    }

    @Test
    void shouldRejectAnUnknownDevice() {
        assertThatThrownBy(() -> useCase.handle(new ChangeDeviceSetpointCommand(ID, WARMER)))
                .isInstanceOf(DeviceNotFound.class);
        assertThat(outbox.events()).isEmpty();
    }

    @Test
    void shouldNeitherChangeNorPublishARefusedCommand() {
        repository.save(deviceIn(DeviceStatus.OFFLINE));

        assertThatThrownBy(() -> useCase.handle(new ChangeDeviceSetpointCommand(ID, WARMER)))
                .isInstanceOf(DeviceOffline.class);

        assertThat(repository.findById(ID).orElseThrow().setpoint()).isEqualTo(DEFAULT);
        assertThat(outbox.events()).isEmpty();
    }

    /** Two instances share nothing but the database: the date of the last command must come from there. */
    @Test
    void shouldRefuseASecondCommandWithin30SecondsEvenFromAnotherInstance() {
        repository.save(deviceIn(DeviceStatus.ONLINE));
        ChangeDeviceSetpointUseCase otherInstance = useCaseAt(NOW.plusSeconds(10));
        useCase.handle(new ChangeDeviceSetpointCommand(ID, WARMER));

        assertThatThrownBy(() -> otherInstance.handle(new ChangeDeviceSetpointCommand(ID, DEFAULT)))
                .isInstanceOf(CommandTooSoon.class);
        assertThat(outbox.events()).hasSize(1);
    }

    private ChangeDeviceSetpointUseCase useCaseAt(Instant now) {
        return new ChangeDeviceSetpointUseCase(repository, outbox, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static Device deviceIn(DeviceStatus status) {
        return Device.restore(
                ID,
                new SerialNumber("VT-00001234"),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()),
                status,
                DEFAULT,
                null);
    }
}
