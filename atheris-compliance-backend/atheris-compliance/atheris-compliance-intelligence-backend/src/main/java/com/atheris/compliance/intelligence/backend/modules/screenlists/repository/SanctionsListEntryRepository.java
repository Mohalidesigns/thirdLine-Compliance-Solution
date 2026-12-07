package com.atheris.compliance.intelligence.backend.modules.screenlists.repository;

import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsListEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SanctionsListEntryRepository extends JpaRepository<SanctionsListEntry, Long> {
    Optional<SanctionsListEntry> findByDatasetIdAndExternalId(Long datasetId, String externalId);
    Page<SanctionsListEntry> findByDatasetId(Long datasetId, Pageable pageable);
    List<SanctionsListEntry> findByDatasetId(Long datasetId);
    long countByDatasetId(Long datasetId);
    void deleteByDatasetId(Long datasetId);
}
