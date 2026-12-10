package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponseHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AssessmentResponseHistoryRepository extends JpaRepository<AssessmentResponseHistory, Long> {
    List<AssessmentResponseHistory> findByResponseIdInOrderByChangedAtDesc(Collection<Long> responseIds);
}
