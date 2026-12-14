package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentStatsDto {
    private long questionCount;
    private long themeCount;
    private long templateCount;
    private long draftTemplates;
    private long approvedTemplates;
    private long adoptedTemplates;
    private long availableTemplates;
    private long pendingApproval;
    private long campaignCount;
    private long activeCampaigns;
    private long instanceCount;
    private long pendingInstances;
    private long submittedInstances;
    private long reviewQueue;
    private long awaitingAttestation;
    private long awaitingAttestationReview;
    private long awaitingFinalApproval;
    private long completedInstances;
    private long overdueInstances;
    private long complianceGaps;
    private long outstandingRemediation;
    private Map<String, Long> byComplianceStatus;
    private Map<String, Long> byDepartment;
    private List<AssessmentInstanceDto> recentActivity;
}
