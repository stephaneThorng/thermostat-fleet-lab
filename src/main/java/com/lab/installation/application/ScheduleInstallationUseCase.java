package com.lab.installation.application;

import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.port.InstallationRepositoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleInstallationUseCase {
    private static final Logger log = LoggerFactory.getLogger(ScheduleInstallationUseCase.class);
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
        log.atInfo()
                .addKeyValue("installation.id", installation.id().value())
                .addKeyValue("serialNumber", installation.serialNumber().value())
                .log("installation scheduled");
        return installation.id();
    }
}
