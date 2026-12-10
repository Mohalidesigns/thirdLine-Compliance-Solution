package com.atheris.compliance.tenant.backend.modules.assessments.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AssessmentReportDto {
    private Long campaignId;
    private String campaignName;
    private long totalInstances;
    private long completedInstances;
    private long overdueInstances;
    private long awaitingReview;
    private long awaitingFinalApproval;
    private long complianceGaps;
    private long failedOrPartialQuestions;
    private long missingEvidence;
    private long outstandingRemediation;
    private Map<String, Long> byComplianceStatus;
    private Map<String, Long> byDepartment;
    private Map<String, Long> byFramework;
    private List<AssessmentInstanceDto> instances;
    private List<AssessmentGapDto> gaps;
    private List<AssessmentEvidenceDto> evidence;
}
