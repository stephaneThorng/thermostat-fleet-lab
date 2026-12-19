package com.lab.installation.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataInstallationRepository extends JpaRepository<InstallationJpaEntity, UUID> {}
