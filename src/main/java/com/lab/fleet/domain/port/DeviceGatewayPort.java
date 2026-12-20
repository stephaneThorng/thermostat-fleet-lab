package com.lab.fleet.domain.port;

import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;

/** The thermostat gateway, which knows whether each device can be reached (simulated in this lab). */
public interface DeviceGatewayPort {

    /**
     * Asks the gateway for the status of one device.
     *
     * @throws DeviceStatusUnavailable when the gateway gives no usable answer for this device: an error, no answer in
     *     time, or a body it cannot read
     * @throws GatewayUnavailable when the gateway is considered down: asking for the other devices is pointless until
     *     it recovers
     */
    DeviceStatus statusOf(SerialNumber serialNumber);
}
