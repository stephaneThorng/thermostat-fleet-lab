package com.lab.installation.application;

import com.lab.installation.domain.event.InstallationEvent;
import com.lab.installation.domain.port.EventOutboxPort;
import java.util.ArrayList;
import java.util.List;

/** Outbox fake: keeps the events received, in order. */
final class RecordingEventOutbox implements EventOutboxPort {

    private final List<InstallationEvent> events = new ArrayList<>();

    @Override
    public void append(InstallationEvent event) {
        events.add(event);
    }

    List<InstallationEvent> events() {
        return List.copyOf(events);
    }
}
