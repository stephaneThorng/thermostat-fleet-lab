package com.lab.fleet.application;

import com.lab.fleet.domain.event.FleetEvent;
import com.lab.fleet.domain.port.EventOutboxPort;
import java.util.ArrayList;
import java.util.List;

/** Outbox fake: keeps the events received, in order. */
final class RecordingEventOutbox implements EventOutboxPort {

    private final List<FleetEvent> events = new ArrayList<>();

    @Override
    public void append(FleetEvent event) {
        events.add(event);
    }

    List<FleetEvent> events() {
        return List.copyOf(events);
    }
}
