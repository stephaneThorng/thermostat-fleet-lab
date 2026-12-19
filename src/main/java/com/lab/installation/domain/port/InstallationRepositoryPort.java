package com.lab.installation.domain.port;

import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import java.util.Optional;

public interface InstallationRepositoryPort {
    void save(Installation installation);

    Optional<Installation> findById(InstallationId id);
}
