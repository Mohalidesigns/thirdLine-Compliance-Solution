package com.atheris.compliance.tenant.backend.modules.screening.repository;

import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningListEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface ScreeningListEntryRepository extends JpaRepository<ScreeningListEntry, Long>,
        JpaSpecificationExecutor<ScreeningListEntry> {
    Optional<ScreeningListEntry> findByDatasetCodeAndExternalId(String datasetCode, String externalId);
    long countByDatasetCode(String datasetCode);
    void deleteByDatasetCode(String datasetCode);
    List<ScreeningListEntry> findByDatasetCode(String datasetCode);
    List<ScreeningListEntry> findByNameIgnoreCase(String name);
    List<ScreeningListEntry> findByNameContainingIgnoreCase(String name);
}
