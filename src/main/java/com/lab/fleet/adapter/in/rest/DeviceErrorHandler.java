package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.DeviceNotFound;
import com.lab.fleet.domain.model.CommandTooSoon;
import com.lab.fleet.domain.model.DeviceOffline;
import com.lab.fleet.domain.model.FleetRuleViolation;
import com.lab.fleet.domain.model.SerialNumberAlreadyInUse;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * The single translation of the Fleet context errors into Problem Details. The switch over the sealed hierarchy has
 * no default: a new business rule does not compile until it has its HTTP status. First in line, before Spring Boot's
 * own Problem Details handler, which would answer a wrong path variable without the problem type.
 */
@RestControllerAdvice(assignableTypes = DeviceController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class DeviceErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(DeviceErrorHandler.class);

    private final Clock clock;
    private final MeterRegistry meterRegistry;

    DeviceErrorHandler(Clock clock, MeterRegistry meterRegistry) {
        this.clock = clock;
        this.meterRegistry = meterRegistry;
        // From 0 at startup: a counter born at its first refusal would hide that refusal from Prometheus.
        refusals("command-too-soon");
        refusals("device-offline");
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onRuleViolation(FleetRuleViolation violation) {
        return switch (violation) {
            case DeviceOffline offline -> {
                log.atWarn()
                        .addKeyValue("serialNumber", offline.serialNumber().value())
                        .addKeyValue("reason", "device-offline")
                        .log("command refused: device offline");
                countRefusal("device-offline");
                yield problem(HttpStatus.CONFLICT, "device-offline", offline.getMessage());
            }
            case CommandTooSoon tooSoon -> {
                log.atInfo()
                        .addKeyValue("serialNumber", tooSoon.serialNumber().value())
                        .addKeyValue("reason", "command-too-soon")
                        .log("command refused: less than 30 s after the previous one");
                countRefusal("command-too-soon");
                yield ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .header(HttpHeaders.RETRY_AFTER, String.valueOf(secondsUntil(tooSoon)))
                        .body(problemDetail(HttpStatus.TOO_MANY_REQUESTS, "command-too-soon", tooSoon.getMessage()));
            }
            // Only raised by the InstallationCompleted listener, never through this controller: kept for
            // exhaustiveness.
            case SerialNumberAlreadyInUse alreadyInUse ->
                problem(HttpStatus.CONFLICT, "serial-number-already-in-use", alreadyInUse.getMessage());
        };
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onNotFound(DeviceNotFound notFound) {
        log.atInfo()
                .addKeyValue("device.reference", notFound.reference())
                .addKeyValue("reason", "device-not-found")
                .log("device not found");
        return problem(HttpStatus.NOT_FOUND, "device-not-found", notFound.getMessage());
    }

    /** A value refused by a value object (serial number, setpoint), or a missing field. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> onInvalidRequest(IllegalArgumentException invalid) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", invalid.getMessage());
    }

    /** A path variable of the wrong type, such as an id that is not a UUID: the same problem as any invalid value. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> onInvalidPathVariable(MethodArgumentTypeMismatchException mismatch) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "invalid-request",
                "%s is not valid: %s".formatted(mismatch.getName(), mismatch.getValue()));
    }

    /** Two simultaneous commands on the same device: the second is refused rather than overwriting the first. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> onConcurrentUpdate(OptimisticLockingFailureException conflict) {
        log.atWarn().addKeyValue("reason", "concurrent-update").log("device updated concurrently");
        return problem(HttpStatus.CONFLICT, "concurrent-update", "The device was modified concurrently, retry");
    }

    /** The logs say which device was refused; the metric says whether it is an isolated case or a general one. */
    private void countRefusal(String reason) {
        refusals(reason).increment();
    }

    private Counter refusals(String reason) {
        return Counter.builder("lab.setpoint.commands.refused")
                .description("Setpoint commands refused by a business rule, by reason")
                .tag("reason", reason)
                .register(meterRegistry);
    }

    /** Whole seconds, rounded up: a client that waits this long is never refused again for the same reason. */
    private long secondsUntil(CommandTooSoon tooSoon) {
        Duration wait = Duration.between(clock.instant(), tooSoon.nextCommandAllowedAt());
        return Math.max(1, wait.plusNanos(999_999_999).toSeconds());
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, @Nullable String detail) {
        return ResponseEntity.status(status).body(problemDetail(status, code, detail));
    }

    private static ProblemDetail problemDetail(HttpStatus status, String code, @Nullable String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("/problems/" + code));
        return problem;
    }
}
