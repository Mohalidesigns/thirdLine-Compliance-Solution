package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateObligation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AssessmentTemplateObligationRepository extends JpaRepository<AssessmentTemplateObligation, Long> {
    List<AssessmentTemplateObligation> findByTemplateId(Long templateId);
    List<AssessmentTemplateObligation> findByTemplateIdIn(Collection<Long> templateIds);
    void deleteByTemplateId(Long templateId);
}
