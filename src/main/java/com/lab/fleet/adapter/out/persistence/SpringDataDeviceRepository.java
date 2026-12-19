package com.lab.fleet.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataDeviceRepository extends JpaRepository<DeviceJpaEntity, UUID> {

    Optional<DeviceJpaEntity> findBySerialNumber(String serialNumber);

    boolean existsBySerialNumber(String serialNumber);
}
