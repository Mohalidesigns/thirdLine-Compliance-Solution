package com.atheris.compliance.intelligence.backend.modules.screenlists.repository;

import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SanctionsProviderRepository extends JpaRepository<SanctionsProvider, Long> {
    Optional<SanctionsProvider> findByCode(String code);
    List<SanctionsProvider> findByEnabledTrue();
}
