package com.atheris.compliance.tenant.backend.modules.assessments.repository;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.time.Instant;

@Repository
public interface AssessmentInstanceRepository extends JpaRepository<AssessmentInstance, Long>,
        JpaSpecificationExecutor<AssessmentInstance> {
    List<AssessmentInstance> findByCampaignIdOrderByInstanceIdAsc(Long campaignId);
    List<AssessmentInstance> findByRespondentUserIdOrderByInstanceIdDesc(Integer respondentUserId);
    Page<AssessmentInstance> findByStatusOrderByInstanceIdDesc(String status, Pageable p);
    long countByCampaignId(Long campaignId);
    long countByStatus(String status);
    long countByStatusIn(List<String> statuses);
    List<AssessmentInstance> findByCampaignIdAndStatusIn(Long campaignId, List<String> statuses);
    long countByCampaignIdAndSubmittedAtAfter(Long campaignId, Instant after);
    long countByCampaignIdAndStatusIn(Long campaignId, List<String> statuses);
    long countByTemplateIdAndStatusNot(Long templateId, String status);
    List<AssessmentInstance> findByStatusNotIn(List<String> statuses);
    List<AssessmentInstance> findByStatusIn(List<String> statuses);
}
