package com.lab.fleet.domain.port;

import com.lab.fleet.domain.event.FleetEvent;

public interface EventOutboxPort {

    void append(FleetEvent event);
}
