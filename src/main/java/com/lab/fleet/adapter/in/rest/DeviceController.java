package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.GetDeviceUseCase;
import com.lab.fleet.domain.model.SerialNumber;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** US3 route. Errors are translated by DeviceErrorHandler. */
@RestController
@RequestMapping("/devices")
class DeviceController {

    private final GetDeviceUseCase getDevice;

    DeviceController(GetDeviceUseCase getDevice) {
        this.getDevice = getDevice;
    }

    @GetMapping("/{serialNumber}")
    DeviceResponse get(@PathVariable String serialNumber) {
        return DeviceResponse.of(getDevice.handle(new SerialNumber(serialNumber)));
    }
}
