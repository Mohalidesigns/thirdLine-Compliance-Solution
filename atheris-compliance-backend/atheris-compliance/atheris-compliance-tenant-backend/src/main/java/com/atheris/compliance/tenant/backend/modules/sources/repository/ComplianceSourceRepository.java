package com.atheris.compliance.tenant.backend.modules.sources.repository;

import com.atheris.compliance.tenant.backend.modules.sources.entity.ComplianceSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceSourceRepository extends JpaRepository<ComplianceSource, Long>, JpaSpecificationExecutor<ComplianceSource> {
    Optional<ComplianceSource> findByCode(String code);
    List<ComplianceSource> findByKind(String kind);
    long countByKind(String kind);
}
