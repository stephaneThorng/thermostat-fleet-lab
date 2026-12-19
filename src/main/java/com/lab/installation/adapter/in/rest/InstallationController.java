package com.lab.installation.adapter.in.rest;

import com.lab.installation.application.CancelInstallationUseCase;
import com.lab.installation.application.CompleteInstallationUseCase;
import com.lab.installation.application.ScheduleInstallationUseCase;
import com.lab.installation.domain.model.InstallationId;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Routes de l'US1, telles que les consignes les fixent. Les erreurs sont traduites par InstallationErrorHandler. */
@RestController
@RequestMapping("/installations")
class InstallationController {

    private final ScheduleInstallationUseCase scheduleInstallation;
    private final CompleteInstallationUseCase completeInstallation;
    private final CancelInstallationUseCase cancelInstallation;

    InstallationController(
            ScheduleInstallationUseCase scheduleInstallation,
            CompleteInstallationUseCase completeInstallation,
            CancelInstallationUseCase cancelInstallation) {
        this.scheduleInstallation = scheduleInstallation;
        this.completeInstallation = completeInstallation;
        this.cancelInstallation = cancelInstallation;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ScheduledInstallationResponse schedule(@RequestBody ScheduleInstallationRequest request) {
        InstallationId id = scheduleInstallation.handle(request.toCommand());
        return new ScheduledInstallationResponse(id.value());
    }

    @PostMapping("/{id}/terminer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void complete(@PathVariable UUID id) {
        completeInstallation.handle(new InstallationId(id));
    }

    @PostMapping("/{id}/annuler")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id) {
        cancelInstallation.handle(new InstallationId(id));
    }
}
