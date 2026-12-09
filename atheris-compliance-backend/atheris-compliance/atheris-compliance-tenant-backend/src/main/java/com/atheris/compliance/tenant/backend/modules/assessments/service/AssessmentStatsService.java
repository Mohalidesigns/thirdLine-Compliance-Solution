package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentStatsDto;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentAdoptionRequestRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentCampaignRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionThemeRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssessmentStatsService {

    private final AssessmentQuestionRepository questions;
    private final AssessmentQuestionThemeRepository themes;
    private final AssessmentTemplateRepository templates;
    private final AssessmentCampaignRepository campaigns;
    private final AssessmentInstanceRepository instances;
    private final AssessmentAdoptionRequestRepository adoptions;

    @Transactional(readOnly = true)
    public AssessmentStatsDto stats() {
        return AssessmentStatsDto.builder()
            .questionCount(questions.count())
            .themeCount(themes.count())
            .templateCount(templates.count())
            .draftTemplates(templates.countByStatus("DRAFT"))
            .approvedTemplates(templates.countByStatus("APPROVED"))
            .pendingApproval(adoptions.countByStatus("PENDING_CCO_APPROVAL") + campaigns.countByStatus("PENDING_CCO_APPROVAL"))
            .campaignCount(campaigns.count())
            .activeCampaigns(campaigns.countByStatus("LAUNCHED"))
            .instanceCount(instances.count())
            .pendingInstances(instances.countByStatus("PENDING") + instances.countByStatus("IN_PROGRESS"))
            .submittedInstances(instances.countByStatus("SUBMITTED"))
            .reviewQueue(instances.countByStatus("SUBMITTED"))
            .build();
    }
}
