package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.ChangeDeviceSetpointUseCase;
import com.lab.fleet.application.FindDeviceBySerialNumberUseCase;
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

/**
 * US3 and US4 routes. A device is addressed by its id ({@code /devices/{id}}); the serial number, all that support
 * has, is a lookup with its own path, which gives back the id. Errors are translated by DeviceErrorHandler.
 */
@RestController
@RequestMapping("/devices")
class DeviceController {

    private final GetDeviceUseCase getDevice;
    private final FindDeviceBySerialNumberUseCase findDeviceBySerialNumber;
    private final ChangeDeviceSetpointUseCase changeDeviceSetpoint;

    DeviceController(
            GetDeviceUseCase getDevice,
            FindDeviceBySerialNumberUseCase findDeviceBySerialNumber,
            ChangeDeviceSetpointUseCase changeDeviceSetpoint) {
        this.getDevice = getDevice;
        this.findDeviceBySerialNumber = findDeviceBySerialNumber;
        this.changeDeviceSetpoint = changeDeviceSetpoint;
    }

    @GetMapping("/{id}")
    DeviceResponse get(@PathVariable UUID id) {
        return DeviceResponse.of(getDevice.handle(new DeviceId(id)));
    }

    @GetMapping("/by-serial-number/{serialNumber}")
    DeviceResponse findBySerialNumber(@PathVariable String serialNumber) {
        return DeviceResponse.of(findDeviceBySerialNumber.handle(new SerialNumber(serialNumber)));
    }

    @PutMapping("/{id}/setpoint")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeSetpoint(@PathVariable UUID id, @RequestBody ChangeDeviceSetpointRequest request) {
        changeDeviceSetpoint.handle(request.toCommand(new DeviceId(id)));
    }
}
