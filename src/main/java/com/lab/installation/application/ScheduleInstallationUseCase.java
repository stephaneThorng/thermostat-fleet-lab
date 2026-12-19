package com.lab.installation.application;

import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.port.InstallationRepositoryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleInstallationUseCase {
    private final InstallationRepositoryPort installationRepository;

    public ScheduleInstallationUseCase(InstallationRepositoryPort installationRepository) {
        this.installationRepository = installationRepository;
    }

    @Transactional
    public InstallationId handle(ScheduleInstallationCommand command) {
        Installation installation = Installation.schedule(
                InstallationId.generate(),
                command.customerId(),
                command.address(),
                command.serialNumber(),
                command.scheduledAt());
        installationRepository.save(installation);
        return installation.id();
    }
}
