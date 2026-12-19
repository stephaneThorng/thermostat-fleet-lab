package com.lab.installation.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.TestcontainersConfiguration;
import com.lab.installation.domain.model.Address;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.InstallationStatus;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** L'adaptateur contre une vraie MariaDB : traduction aller-retour, mise à jour du statut, verrouillage optimiste. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JpaInstallationRepositoryTest {

    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final Address ADDRESS = new Address("12 rue des Lilas", "75011", "Paris");
    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-22T09:00:00.123456Z");
    private static final Instant NOW = Instant.parse("2026-12-22T11:30:00Z");

    @Autowired
    private JpaInstallationRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldFindSavedInstallationWithAllItsValues() {
        InstallationId id = InstallationId.generate();
        repository.save(Installation.schedule(id, CUSTOMER_ID, ADDRESS, SERIAL_NUMBER, SCHEDULED_AT));

        Installation found = repository.findById(id).orElseThrow();

        assertThat(found.id()).isEqualTo(id);
        assertThat(found.customerId()).isEqualTo(CUSTOMER_ID);
        assertThat(found.address()).isEqualTo(ADDRESS);
        assertThat(found.serialNumber()).isEqualTo(SERIAL_NUMBER);
        assertThat(found.scheduledAt()).isEqualTo(SCHEDULED_AT);
        assertThat(found.status()).isEqualTo(InstallationStatus.SCHEDULED);
    }

    @Test
    void shouldSaveNewStatusOfExistingInstallation() {
        InstallationId id = savedScheduledInstallation();
        Installation installation = repository.findById(id).orElseThrow();
        installation.complete(NOW);

        repository.save(installation);

        assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(InstallationStatus.COMPLETED);
    }

    @Test
    void shouldFindNothingForUnknownIdentifier() {
        assertThat(repository.findById(InstallationId.generate())).isEmpty();
    }

    @Test
    void shouldRefuseToOverwriteConcurrentModification() {
        InstallationId id = savedScheduledInstallation();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        TransactionTemplate concurrentTransaction = new TransactionTemplate(transactionManager);
        concurrentTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                    Installation stale = repository.findById(id).orElseThrow();
                    concurrentTransaction.executeWithoutResult(concurrent -> {
                        Installation fresh = repository.findById(id).orElseThrow();
                        fresh.cancel(NOW);
                        repository.save(fresh);
                    });
                    stale.complete(NOW);
                    repository.save(stale);
                }))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(InstallationStatus.CANCELLED);
    }

    private InstallationId savedScheduledInstallation() {
        InstallationId id = InstallationId.generate();
        repository.save(Installation.schedule(id, CUSTOMER_ID, ADDRESS, SERIAL_NUMBER, SCHEDULED_AT));
        return id;
    }
}
