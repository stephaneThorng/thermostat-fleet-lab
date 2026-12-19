package com.lab.installation.adapter.out.persistence;

import com.lab.installation.domain.model.Address;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.Installation;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.InstallationStatus;
import com.lab.installation.domain.model.SerialNumber;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;

/** Row of the installation table: the JPA translation of the aggregate, which never leaves this adapter. */
@Entity
@Table(name = "installation")
// Hibernate fills the fields by reflection right after the JPA constructor: they are never null once loaded.
@SuppressWarnings("NotNullFieldNotInitialized")
class InstallationJpaEntity {

    @Id
    private UUID id;

    private UUID customerId;
    private String street;
    private String postalCode;
    private String city;
    private String serialNumber;
    private Instant scheduledAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private InstallationStatus status;

    /** Optimistic locking: of two transactions changing the same installation, the second fails (409). */
    @Version
    private @Nullable Long version;

    /** For JPA only. */
    protected InstallationJpaEntity() {}

    private InstallationJpaEntity(Installation installation) {
        this.id = installation.id().value();
        this.customerId = installation.customerId().value();
        this.street = installation.address().street();
        this.postalCode = installation.address().postalCode();
        this.city = installation.address().city();
        this.serialNumber = installation.serialNumber().value();
        this.scheduledAt = installation.scheduledAt();
        this.status = installation.status();
    }

    static InstallationJpaEntity from(Installation installation) {
        return new InstallationJpaEntity(installation);
    }

    /** Only the status changes during the life of an installation. */
    InstallationJpaEntity update(Installation installation) {
        this.status = installation.status();
        return this;
    }

    Installation toDomain() {
        return Installation.restore(
                new InstallationId(id),
                new CustomerId(customerId),
                new Address(street, postalCode, city),
                new SerialNumber(serialNumber),
                scheduledAt,
                status);
    }
}
