package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentAttestation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AssessmentAttestationRepository extends JpaRepository<AssessmentAttestation, Long> {
    List<AssessmentAttestation> findByInstanceIdOrderByConfirmedAtDesc(Long instanceId);
    List<AssessmentAttestation> findByInstanceIdInOrderByConfirmedAtDesc(Collection<Long> instanceIds);
    long countByInstanceId(Long instanceId);
    long countByInstanceIdIn(Collection<Long> instanceIds);
}
