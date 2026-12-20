package com.lab.fleet.application;

import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceGatewayPort;
import com.lab.fleet.domain.port.DeviceStatusUnavailable;
import com.lab.fleet.domain.port.GatewayUnavailable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Gateway fake: reports ONLINE unless told otherwise, and remembers which devices it was asked about. */
final class FakeDeviceGateway implements DeviceGatewayPort {

    private final Map<SerialNumber, DeviceStatus> statuses = new HashMap<>();
    private final Set<SerialNumber> failing = new HashSet<>();
    private final List<SerialNumber> asked = new ArrayList<>();
    private boolean down;

    @Override
    public DeviceStatus statusOf(SerialNumber serialNumber) {
        asked.add(serialNumber);
        if (down) {
            throw new GatewayUnavailable(new IllegalStateException("circuit breaker open"));
        }
        if (failing.contains(serialNumber)) {
            throw new DeviceStatusUnavailable(serialNumber, new IllegalStateException("503 from the gateway"));
        }
        return statuses.getOrDefault(serialNumber, DeviceStatus.ONLINE);
    }

    void reports(SerialNumber serialNumber, DeviceStatus status) {
        statuses.put(serialNumber, status);
    }

    void failsFor(SerialNumber serialNumber) {
        failing.add(serialNumber);
    }

    void goesDown() {
        down = true;
    }

    List<SerialNumber> asked() {
        return List.copyOf(asked);
    }
}
