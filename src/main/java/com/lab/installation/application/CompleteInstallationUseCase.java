package com.lab.installation.application;

import com.lab.installation.domain.event.InstallationCompleted;
import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.port.EventOutboxPort;
import com.lab.installation.domain.port.InstallationRepositoryPort;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompleteInstallationUseCase {
    private static final Logger log = LoggerFactory.getLogger(CompleteInstallationUseCase.class);
    private final InstallationRepositoryPort installationRepository;
    private final EventOutboxPort eventOutbox;
    private final Clock clock;

    public CompleteInstallationUseCase(
            InstallationRepositoryPort installationRepository, EventOutboxPort eventOutbox, Clock clock) {
        this.installationRepository = installationRepository;
        this.eventOutbox = eventOutbox;
        this.clock = clock;
    }

    @Transactional
    public InstallationId handle(InstallationId installationId) {

        Installation installation = installationRepository
                .findById(installationId)
                .orElseThrow(() -> new InstallationNotFound(installationId));
        InstallationCompleted installationCompleted = installation.complete(clock.instant());
        installationRepository.save(installation);
        eventOutbox.append(installationCompleted);
        log.atInfo()
                .addKeyValue("installation.id", installationId.value())
                .addKeyValue("serialNumber", installation.serialNumber().value())
                .log("installation completed");
        return installation.id();
    }
}
