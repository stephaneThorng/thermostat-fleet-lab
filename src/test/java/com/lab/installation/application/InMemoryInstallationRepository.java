package com.lab.installation.application;

import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.port.InstallationRepositoryPort;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Repository fake. It stores a copy: a use case that forgets save() leaves the old state in memory, as a real database
 * would.
 */
final class InMemoryInstallationRepository implements InstallationRepositoryPort {

    private final Map<InstallationId, Installation> installations = new HashMap<>();

    @Override
    public void save(Installation installation) {
        installations.put(installation.id(), copyOf(installation));
    }

    @Override
    public Optional<Installation> findById(InstallationId id) {
        return Optional.ofNullable(installations.get(id)).map(InMemoryInstallationRepository::copyOf);
    }

    private static Installation copyOf(Installation installation) {
        return Installation.restore(
                installation.id(),
                installation.customerId(),
                installation.address(),
                installation.serialNumber(),
                installation.scheduledAt(),
                installation.status());
    }
}
