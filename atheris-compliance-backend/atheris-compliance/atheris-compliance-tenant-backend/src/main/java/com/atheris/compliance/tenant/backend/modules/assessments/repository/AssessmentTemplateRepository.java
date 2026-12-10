package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssessmentTemplateRepository extends JpaRepository<AssessmentTemplate, Long>,
        JpaSpecificationExecutor<AssessmentTemplate> {
    List<AssessmentTemplate> findAllByOrderByUpdatedAtDesc();
    long countByStatus(String status);
    List<AssessmentTemplate> findByAdoptedTrueAndStatusOrderByNameAsc(String status);
}
