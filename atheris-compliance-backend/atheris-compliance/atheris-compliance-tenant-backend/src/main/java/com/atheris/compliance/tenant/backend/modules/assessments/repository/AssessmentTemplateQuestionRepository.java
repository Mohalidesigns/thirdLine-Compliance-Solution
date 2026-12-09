package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AssessmentTemplateQuestionRepository extends JpaRepository<AssessmentTemplateQuestion, Long> {
    List<AssessmentTemplateQuestion> findByTemplateIdOrderByOrdinalAsc(Long templateId);
    void deleteByTemplateId(Long templateId);
    long countByTemplateId(Long templateId);
    long countByQuestionId(Long questionId);
}
