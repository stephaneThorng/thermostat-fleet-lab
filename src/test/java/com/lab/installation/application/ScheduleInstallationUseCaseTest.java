package com.lab.installation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.installation.domain.model.Address;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.InstallationStatus;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScheduleInstallationUseCaseTest {

    private static final ScheduleInstallationCommand COMMAND = new ScheduleInstallationCommand(
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222")),
            new Address("12 rue des Lilas", "75011", "Paris"),
            new SerialNumber("VT-00001234"),
            Instant.parse("2026-12-22T09:00:00Z"));

    private final InMemoryInstallationRepository repository = new InMemoryInstallationRepository();
    private final ScheduleInstallationUseCase useCase = new ScheduleInstallationUseCase(repository);

    @Test
    void shouldSaveScheduledInstallationWithCommandData() {
        InstallationId id = useCase.handle(COMMAND);

        Installation saved = repository.findById(id).orElseThrow();
        assertThat(saved.status()).isEqualTo(InstallationStatus.SCHEDULED);
        assertThat(saved.customerId()).isEqualTo(COMMAND.customerId());
        assertThat(saved.address()).isEqualTo(COMMAND.address());
        assertThat(saved.serialNumber()).isEqualTo(COMMAND.serialNumber());
        assertThat(saved.scheduledAt()).isEqualTo(COMMAND.scheduledAt());
    }

    @Test
    void shouldGiveEachInstallationItsOwnId() {
        assertThat(useCase.handle(COMMAND)).isNotEqualTo(useCase.handle(COMMAND));
    }
}
