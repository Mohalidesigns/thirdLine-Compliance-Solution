package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentStatsDto {
    private long questionCount;
    private long themeCount;
    private long templateCount;
    private long draftTemplates;
    private long approvedTemplates;
    private long pendingApproval;
    private long campaignCount;
    private long activeCampaigns;
    private long instanceCount;
    private long pendingInstances;
    private long submittedInstances;
    private long reviewQueue;
}
