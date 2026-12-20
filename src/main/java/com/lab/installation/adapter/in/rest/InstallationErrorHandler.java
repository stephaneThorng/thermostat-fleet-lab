package com.lab.installation.adapter.in.rest;

import com.lab.installation.application.InstallationNotFound;
import com.lab.installation.domain.model.InstallationRuleViolation;
import com.lab.installation.domain.model.InvalidStatusTransition;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * The single translation of the Installation context errors into Problem Details (ADR-0002). The switch over the sealed
 * hierarchy has no default: a new business rule does not compile until it has its HTTP status. First in line, before
 * Spring Boot's own Problem Details handler, which would answer a wrong path variable without the problem type.
 */
@RestControllerAdvice(assignableTypes = InstallationController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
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
        log.atInfo()
                .addKeyValue("installation.id", notFound.installationId().value())
                .addKeyValue("reason", "installation-not-found")
                .log("Installation not found");
        return problem(HttpStatus.NOT_FOUND, "installation-not-found", notFound.getMessage());
    }

    /** A value refused by a value object, or a missing field, while parsing the request. */
    @ExceptionHandler
    ProblemDetail onInvalidRequest(IllegalArgumentException invalid) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", invalid.getMessage());
    }

    /** A path variable of the wrong type, such as an id that is not a UUID: the same problem as any invalid value. */
    @ExceptionHandler
    ProblemDetail onInvalidPathVariable(MethodArgumentTypeMismatchException mismatch) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "invalid-request",
                "%s is not valid: %s".formatted(mismatch.getName(), mismatch.getValue()));
    }

    /** Two simultaneous changes to the same installation: the second is refused rather than overwriting the first. */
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
