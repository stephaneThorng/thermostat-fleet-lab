package com.lab.installation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.installation.domain.event.InstallationCancelled;
import com.lab.installation.domain.model.Address;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.InstallationStatus;
import com.lab.installation.domain.model.InvalidStatusTransition;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CancelInstallationUseCaseTest {

    private static final InstallationId ID =
            new InstallationId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final Instant NOW = Instant.parse("2026-12-22T11:30:00Z");

    private final InMemoryInstallationRepository repository = new InMemoryInstallationRepository();
    private final RecordingEventOutbox outbox = new RecordingEventOutbox();
    private final CancelInstallationUseCase useCase =
            new CancelInstallationUseCase(repository, outbox, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void shouldSaveInstallationAsCancelled() {
        repository.save(installationIn(InstallationStatus.SCHEDULED));

        useCase.handle(ID);

        assertThat(repository.findById(ID).orElseThrow().status()).isEqualTo(InstallationStatus.CANCELLED);
    }

    @Test
    void shouldAppendInstallationCancelledToOutboxWithCancellationTimeFromClock() {
        repository.save(installationIn(InstallationStatus.SCHEDULED));

        useCase.handle(ID);

        assertThat(outbox.events()).containsExactly(new InstallationCancelled(ID, CUSTOMER_ID, SERIAL_NUMBER, NOW));
    }

    @Test
    void shouldRejectUnknownInstallation() {
        assertThatThrownBy(() -> useCase.handle(ID)).isInstanceOf(InstallationNotFound.class);
        assertThat(outbox.events()).isEmpty();
    }

    @Test
    void shouldNeitherChangeNorPublishWhenCancellingCompletedInstallation() {
        repository.save(installationIn(InstallationStatus.COMPLETED));

        assertThatThrownBy(() -> useCase.handle(ID)).isInstanceOf(InvalidStatusTransition.class);
        assertThat(repository.findById(ID).orElseThrow().status()).isEqualTo(InstallationStatus.COMPLETED);
        assertThat(outbox.events()).isEmpty();
    }

    private static Installation installationIn(InstallationStatus status) {
        return Installation.restore(
                ID,
                CUSTOMER_ID,
                new Address("12 rue des Lilas", "75011", "Paris"),
                SERIAL_NUMBER,
                Instant.parse("2026-12-22T09:00:00Z"),
                status);
    }
}
