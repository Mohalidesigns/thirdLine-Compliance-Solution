package com.atheris.compliance.tenant.backend.modules.sources.repository;

import com.atheris.compliance.tenant.backend.modules.sources.entity.SourceControl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface SourceControlRepository extends JpaRepository<SourceControl, Long> {
    List<SourceControl> findBySourceId(Long sourceId);
    List<SourceControl> findBySourceIdIn(Collection<Long> sourceIds);
    void deleteBySourceId(Long sourceId);
}
