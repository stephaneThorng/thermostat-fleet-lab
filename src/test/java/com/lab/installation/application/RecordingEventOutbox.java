package com.lab.installation.application;

import com.lab.installation.domain.event.InstallationEvent;
import com.lab.installation.domain.port.EventOutboxPort;
import java.util.ArrayList;
import java.util.List;

/** Fake de l'outbox : garde les événements reçus, dans l'ordre. */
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
