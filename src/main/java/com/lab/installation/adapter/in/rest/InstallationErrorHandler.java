package com.lab.installation.adapter.in.rest;

import com.lab.installation.application.InstallationNotFound;
import com.lab.installation.domain.model.InstallationRuleViolation;
import com.lab.installation.domain.model.InvalidStatusTransition;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * La seule traduction des erreurs du contexte Installation en Problem Details (ADR-0002). Le switch sur la hiérarchie
 * sealed n'a pas de default : une nouvelle règle métier ne compile pas tant qu'elle n'a pas son statut HTTP.
 */
@RestControllerAdvice(assignableTypes = InstallationController.class)
class InstallationErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(InstallationErrorHandler.class);

    @ExceptionHandler
    ProblemDetail onRuleViolation(InstallationRuleViolation violation) {
        return switch (violation) {
            case InvalidStatusTransition transition -> {
                log.atWarn()
                        .addKeyValue(
                                "installation.id", transition.installationId().value())
                        .addKeyValue("reason", "invalid-status-transition")
                        .log("Installation transition refused: {} to {}", transition.from(), transition.to());
                yield problem(HttpStatus.CONFLICT, "invalid-status-transition", transition.getMessage());
            }
        };
    }

    @ExceptionHandler
    ProblemDetail onNotFound(InstallationNotFound notFound) {
        return problem(HttpStatus.NOT_FOUND, "installation-not-found", notFound.getMessage());
    }

    /** Une valeur refusée par un value object, ou un champ manquant, lors du parsing de la requête. */
    @ExceptionHandler
    ProblemDetail onInvalidRequest(IllegalArgumentException invalid) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", invalid.getMessage());
    }

    /** Deux modifications simultanées de la même installation : la seconde est refusée plutôt qu'écrasée. */
    @ExceptionHandler
    ProblemDetail onConcurrentUpdate(OptimisticLockingFailureException conflict) {
        log.atWarn().addKeyValue("reason", "concurrent-update").log("Installation updated concurrently");
        return problem(HttpStatus.CONFLICT, "concurrent-update", "The installation was modified concurrently, retry");
    }

    private static ProblemDetail problem(HttpStatus status, String code, @Nullable String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("/problems/" + code));
        return problem;
    }
}
