package com.lab.fleet.domain.port;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.model.Temperature;
import java.time.Instant;
import java.util.List;

/**
 * The device_summary read model (US6), fed by the Fleet events and read by the customer's devices route. The events
 * may arrive twice, late, or in any order (two instances relay the outbox): each write keeps, field by field, the most
 * recent change, so the view ends up the same whatever the order.
 */
public interface DeviceSummaryPort {

    /** Records the device's identity and initial state; a status or setpoint changed later is kept. */
    void add(DeviceSummary summary, Instant activatedAt);

    /** Records the status, unless the view holds a more recent one; works before the activation is recorded too. */
    void updateStatus(DeviceId deviceId, DeviceStatus status, Instant changedAt);

    /** Records the setpoint, unless the view holds a more recent one; works before the activation is recorded too. */
    void updateSetpoint(DeviceId deviceId, Temperature setpoint, Instant changedAt);

    /** The customer's devices whose activation is recorded. */
    List<DeviceSummary> findByCustomer(CustomerId customerId);
}
