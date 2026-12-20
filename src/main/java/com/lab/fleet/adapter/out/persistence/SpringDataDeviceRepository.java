package com.lab.fleet.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataDeviceRepository extends JpaRepository<DeviceJpaEntity, UUID> {

    Optional<DeviceJpaEntity> findBySerialNumber(String serialNumber);

    boolean existsBySerialNumber(String serialNumber);

    /** The first batch: ordered by primary key, so the database reads the index instead of sorting the table. */
    List<DeviceJpaEntity> findByOrderByIdAsc(Limit limit);

    /** The next batches: "after this id" (keyset), which stays fast at any depth, unlike an OFFSET. */
    List<DeviceJpaEntity> findByIdGreaterThanOrderByIdAsc(UUID after, Limit limit);
}
