package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstanceObligation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AssessmentInstanceObligationRepository extends JpaRepository<AssessmentInstanceObligation, Long> {
    List<AssessmentInstanceObligation> findByInstanceId(Long instanceId);
    List<AssessmentInstanceObligation> findByInstanceIdIn(Collection<Long> instanceIds);
    List<AssessmentInstanceObligation> findByObligationIdIn(Collection<Long> obligationIds);
    void deleteByInstanceId(Long instanceId);
}
