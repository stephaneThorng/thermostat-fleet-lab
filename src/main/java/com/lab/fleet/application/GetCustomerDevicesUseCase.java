package com.lab.fleet.application;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.port.DeviceSummaryPort;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** US6, read side: a customer's devices, read from device_summary only, never from the device table. */
@Service
public class GetCustomerDevicesUseCase {

    private final DeviceSummaryPort deviceSummaries;

    public GetCustomerDevicesUseCase(DeviceSummaryPort deviceSummaries) {
        this.deviceSummaries = deviceSummaries;
    }

    /** Empty for a customer without device: the view does not know customers, only their devices. */
    @Transactional(readOnly = true)
    public List<DeviceSummary> handle(CustomerId customerId) {
        return deviceSummaries.findByCustomer(customerId);
    }
}
