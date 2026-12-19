package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.DeviceNotFound;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** The single translation of the Fleet context errors into Problem Details. */
@RestControllerAdvice(assignableTypes = DeviceController.class)
class DeviceErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(DeviceErrorHandler.class);

    @ExceptionHandler
    ProblemDetail onNotFound(DeviceNotFound notFound) {
        log.atInfo()
                .addKeyValue("serialNumber", notFound.serialNumber().value())
                .addKeyValue("reason", "device-not-found")
                .log("device not found");
        return problem(HttpStatus.NOT_FOUND, "device-not-found", notFound.getMessage());
    }

    /** A serial number refused by its value object. */
    @ExceptionHandler
    ProblemDetail onInvalidRequest(IllegalArgumentException invalid) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", invalid.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String code, @Nullable String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("/problems/" + code));
        return problem;
    }
}
