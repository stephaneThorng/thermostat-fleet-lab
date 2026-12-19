package com.lab.installation.adapter.out.persistence;

import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.port.InstallationRepositoryPort;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Implements the domain port with Spring Data JPA, translating the aggregate to its entity and back. */
@Component
class JpaInstallationRepository implements InstallationRepositoryPort {

    private final SpringDataInstallationRepository installations;

    JpaInstallationRepository(SpringDataInstallationRepository installations) {
        this.installations = installations;
    }

    /**
     * In the use case transaction, the entity is the one loaded by findById: its version is checked on write, and a
     * concurrent change fails instead of being overwritten.
     */
    @Override
    public void save(Installation installation) {
        InstallationJpaEntity entity = installations
                .findById(installation.id().value())
                .map(existing -> existing.update(installation))
                .orElseGet(() -> InstallationJpaEntity.from(installation));
        installations.save(entity);
    }

    @Override
    public Optional<Installation> findById(InstallationId id) {
        return installations.findById(id.value()).map(InstallationJpaEntity::toDomain);
    }
}
