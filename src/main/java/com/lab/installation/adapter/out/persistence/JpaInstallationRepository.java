package com.lab.installation.adapter.out.persistence;

import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.port.InstallationRepositoryPort;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Implémente le port du domaine avec Spring Data JPA, en traduisant l'agrégat vers son entité et inversement. */
@Component
class JpaInstallationRepository implements InstallationRepositoryPort {

    private final SpringDataInstallationRepository installations;

    JpaInstallationRepository(SpringDataInstallationRepository installations) {
        this.installations = installations;
    }

    /**
     * Dans la transaction du cas d'usage, l'entité est celle chargée par findById : sa version est vérifiée à
     * l'écriture, et une modification concurrente échoue au lieu d'être écrasée.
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
