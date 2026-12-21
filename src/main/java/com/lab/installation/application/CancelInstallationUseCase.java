package com.lab.installation.application;

import com.lab.installation.domain.event.InstallationCancelled;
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
public class CancelInstallationUseCase {

    private static final Logger log = LoggerFactory.getLogger(CancelInstallationUseCase.class);
    private final InstallationRepositoryPort installationRepository;
    private final EventOutboxPort eventOutbox;
    private final Clock clock;

    public CancelInstallationUseCase(
            InstallationRepositoryPort installationRepository, EventOutboxPort eventOutbox, Clock clock) {
        this.installationRepository = installationRepository;
        this.eventOutbox = eventOutbox;
        this.clock = clock;
    }

    @Transactional
    public void handle(InstallationId installationId) {
        Installation installation = this.installationRepository
                .findById(installationId)
                .orElseThrow(() -> new InstallationNotFound(installationId));
        InstallationCancelled cancelled = installation.cancel(clock.instant());
        this.installationRepository.save(installation);
        this.eventOutbox.append(cancelled);
        log.atInfo()
                .addKeyValue("installation.id", installationId.value())
                .addKeyValue("serialNumber", installation.serialNumber().value())
                .log("installation cancelled");
    }
}
