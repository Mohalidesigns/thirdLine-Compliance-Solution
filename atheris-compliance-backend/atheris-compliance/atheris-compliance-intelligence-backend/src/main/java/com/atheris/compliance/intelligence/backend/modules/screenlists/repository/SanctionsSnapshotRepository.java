package com.atheris.compliance.intelligence.backend.modules.screenlists.repository;

import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SanctionsSnapshotRepository extends JpaRepository<SanctionsSnapshot, Long> {
    Optional<SanctionsSnapshot> findTopByDatasetIdOrderByFetchedAtDesc(Long datasetId);
    List<SanctionsSnapshot> findByDatasetIdOrderByFetchedAtDesc(Long datasetId);
    boolean existsByDatasetIdAndVersion(Long datasetId, String version);
    void deleteByDatasetId(Long datasetId);
}
