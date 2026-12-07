package com.atheris.compliance.tenant.backend.modules.screening.repository;

import com.atheris.compliance.tenant.backend.modules.screening.entity.MonitoredEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface MonitoredEntityRepository extends JpaRepository<MonitoredEntity, Long>,
        JpaSpecificationExecutor<MonitoredEntity> {
    List<MonitoredEntity> findByStatus(String status);
    long countByStatus(String status);
}
