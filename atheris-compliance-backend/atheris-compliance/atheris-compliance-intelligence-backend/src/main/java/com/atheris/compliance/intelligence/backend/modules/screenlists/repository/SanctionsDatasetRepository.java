package com.atheris.compliance.intelligence.backend.modules.screenlists.repository;

import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsDataset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SanctionsDatasetRepository extends JpaRepository<SanctionsDataset, Long> {
    Optional<SanctionsDataset> findByCode(String code);
    List<SanctionsDataset> findByEnabledTrue();
    List<SanctionsDataset> findByProviderId(Long providerId);
}
