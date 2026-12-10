package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AssessmentResponseRepository extends JpaRepository<AssessmentResponse, Long> {
    List<AssessmentResponse> findByInstanceIdOrderByOrdinalAsc(Long instanceId);
    List<AssessmentResponse> findByInstanceIdInOrderByInstanceIdAscOrdinalAsc(Collection<Long> instanceIds);
    List<AssessmentResponse> findByQuestionIdIn(Collection<Long> questionIds);
    void deleteByInstanceId(Long instanceId);
    long countByInstanceId(Long instanceId);
}
