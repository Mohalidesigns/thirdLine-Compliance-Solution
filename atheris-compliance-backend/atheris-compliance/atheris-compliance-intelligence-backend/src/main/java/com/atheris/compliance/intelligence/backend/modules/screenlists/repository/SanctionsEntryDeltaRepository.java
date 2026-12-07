package com.atheris.compliance.intelligence.backend.modules.screenlists.repository;

import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsEntryDelta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SanctionsEntryDeltaRepository extends JpaRepository<SanctionsEntryDelta, Long> {
    List<SanctionsEntryDelta> findByDatasetIdAndVersion(Long datasetId, String version);
    List<SanctionsEntryDelta> findByDatasetIdOrderByDeltaIdDesc(Long datasetId);
    void deleteByDatasetId(Long datasetId);
}
