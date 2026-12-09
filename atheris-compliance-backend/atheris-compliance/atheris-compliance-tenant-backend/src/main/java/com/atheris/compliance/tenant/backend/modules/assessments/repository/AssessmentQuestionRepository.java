package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AssessmentQuestionRepository extends JpaRepository<AssessmentQuestion, Long>,
        JpaSpecificationExecutor<AssessmentQuestion> {
    List<AssessmentQuestion> findByThemeId(Integer themeId);
    List<AssessmentQuestion> findByQuestionIdIn(Collection<Long> ids);
    List<AssessmentQuestion> findByLinkedControlIdIn(Collection<Integer> controlIds);
    long countByThemeId(Integer themeId);
    long countByStatus(String status);
}
