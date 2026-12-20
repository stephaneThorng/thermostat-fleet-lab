package com.lab.fleet.adapter.in.rest;

import com.lab.fleet.application.GetCustomerDevicesUseCase;
import com.lab.fleet.domain.model.CustomerId;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** US6: the read side, served from the device_summary view only. */
@RestController
class CustomerDevicesController {

    private final GetCustomerDevicesUseCase getCustomerDevices;

    CustomerDevicesController(GetCustomerDevicesUseCase getCustomerDevices) {
        this.getCustomerDevices = getCustomerDevices;
    }

    @GetMapping("/customers/{id}/devices")
    CustomerDevicesResponse get(@PathVariable UUID id) {
        return CustomerDevicesResponse.of(id, getCustomerDevices.handle(new CustomerId(id)));
    }
}
