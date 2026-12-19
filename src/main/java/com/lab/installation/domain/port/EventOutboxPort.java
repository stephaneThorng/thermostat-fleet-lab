package com.lab.installation.domain.port;

import com.lab.installation.domain.event.InstallationEvent;

public interface EventOutboxPort {

    void append(InstallationEvent event);
}
