package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.ChangeSetpointUseCase;
import com.lab.fleet.application.GetDeviceUseCase;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.SerialNumber;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** US3 and US4 routes. Errors are translated by DeviceErrorHandler. */
@RestController
@RequestMapping("/devices")
class DeviceController {

    private final GetDeviceUseCase getDevice;
    private final ChangeSetpointUseCase changeSetpoint;

    DeviceController(GetDeviceUseCase getDevice, ChangeSetpointUseCase changeSetpoint) {
        this.getDevice = getDevice;
        this.changeSetpoint = changeSetpoint;
    }

    @GetMapping("/{serialNumber}")
    DeviceResponse get(@PathVariable String serialNumber) {
        return DeviceResponse.of(getDevice.handle(new SerialNumber(serialNumber)));
    }

    @PutMapping("/{id}/setpoint")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeSetpoint(@PathVariable UUID id, @RequestBody ChangeSetpointRequest request) {
        changeSetpoint.handle(request.toCommand(new DeviceId(id)));
    }
}
