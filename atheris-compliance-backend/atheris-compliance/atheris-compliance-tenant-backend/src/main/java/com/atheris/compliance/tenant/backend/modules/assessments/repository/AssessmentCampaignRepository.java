package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentCampaign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface AssessmentCampaignRepository extends JpaRepository<AssessmentCampaign, Long>,
        JpaSpecificationExecutor<AssessmentCampaign> {
    long countByStatus(String status);
    long countByTemplateId(Long templateId);
    java.util.Optional<AssessmentCampaign> findFirstByCreatedByUserId(Integer userId);
}
