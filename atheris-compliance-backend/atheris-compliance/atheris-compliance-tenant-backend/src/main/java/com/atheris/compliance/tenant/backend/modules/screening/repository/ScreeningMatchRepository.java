package com.atheris.compliance.tenant.backend.modules.screening.repository;

import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScreeningMatchRepository extends JpaRepository<ScreeningMatch, Long> {
    List<ScreeningMatch> findByMonitoredEntityId(Long monitoredEntityId);
    Optional<ScreeningMatch> findByMonitoredEntityIdAndDatasetCodeAndExternalId(
        Long monitoredEntityId, String datasetCode, String externalId);
    void deleteByMonitoredEntityId(Long monitoredEntityId);
}
