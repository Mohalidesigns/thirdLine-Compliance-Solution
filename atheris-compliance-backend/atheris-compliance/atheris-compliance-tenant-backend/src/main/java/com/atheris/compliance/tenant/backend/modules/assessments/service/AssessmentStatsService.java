package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentStatsDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentInstanceDto;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentAdoptionRequestRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentCampaignRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionThemeRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentResponseRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.findings.entity.Finding;
import com.atheris.compliance.tenant.backend.modules.findings.repository.FindingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.Comparator;

@Service
@RequiredArgsConstructor
public class AssessmentStatsService {

    private final AssessmentQuestionRepository questions;
    private final AssessmentQuestionThemeRepository themes;
    private final AssessmentTemplateRepository templates;
    private final AssessmentCampaignRepository campaigns;
    private final AssessmentInstanceRepository instances;
    private final AssessmentAdoptionRequestRepository adoptions;
    private final AssessmentResponseRepository responses;
    private final AssessmentQuestionRepository questionRows;
    private final FindingRepository findings;

    @Transactional(readOnly = true)
    public AssessmentStatsDto stats() {
        var allInstances = instances.findAll();
        var campaignById = campaigns.findAll().stream().collect(Collectors.toMap(c -> c.getCampaignId(), c -> c));
        Set<Long> finalisedIds = allInstances.stream().filter(i -> List.of("FINALISED", "CLOSED").contains(i.getStatus()))
            .map(AssessmentInstance::getInstanceId).collect(Collectors.toSet());
        long awaitingFinalApproval = allInstances.stream().filter(i -> "PENDING_FINAL_APPROVAL".equals(i.getStatus())).count();
        long awaitingAttestationReview = allInstances.stream().filter(i -> "NEEDS_ATTESTATION".equals(i.getStatus())).count();
        long overdue = allInstances.stream().filter(i -> List.of("PENDING", "IN_PROGRESS", "NEEDS_ATTESTATION", "SUBMITTED", "RESUBMITTED", "UNDER_REVIEW", "PENDING_FINAL_APPROVAL")
            .contains(i.getStatus())).filter(i -> campaignById.get(i.getCampaignId()) != null)
            .filter(i -> campaignById.get(i.getCampaignId()).getResponseDeadline() != null
                && campaignById.get(i.getCampaignId()).getResponseDeadline().isBefore(LocalDate.now())).count();
        var acceptedIds = allInstances.stream().filter(i -> List.of("FINALISED", "CLOSED")
            .contains(i.getStatus())).map(i -> i.getInstanceId()).collect(Collectors.toSet());
        List<AssessmentResponse> responseRows = acceptedIds.isEmpty() ? List.of()
            : responses.findByInstanceIdInOrderByInstanceIdAscOrdinalAsc(acceptedIds);
        var questionIds = responseRows.stream().map(AssessmentResponse::getQuestionId).distinct().toList();
        List<AssessmentQuestion> qs = questionIds.isEmpty() ? List.of() : questionRows.findByQuestionIdIn(questionIds);
        var questionById = qs.stream().collect(java.util.stream.Collectors.toMap(q -> q.getQuestionId(), q -> q));
        long gaps = 0;
        for (AssessmentResponse r : responseRows) {
            if (!finalisedIds.contains(r.getInstanceId())) continue;
            String answer = r.getResponseValue();
            var q = questionById.get(r.getQuestionId());
            if (q != null && ("No".equalsIgnoreCase(answer) || "Partially".equalsIgnoreCase(answer) || "Partial".equalsIgnoreCase(answer))) gaps++;
        }
        var byComplianceStatus = allInstances.stream().filter(i -> finalisedIds.contains(i.getInstanceId()) && i.getComplianceStatus() != null)
            .collect(Collectors.groupingBy(i -> i.getComplianceStatus(), Collectors.counting()));
        var byDepartment = allInstances.stream().filter(i -> finalisedIds.contains(i.getInstanceId())).collect(Collectors.groupingBy(i -> i.getDepartmentName() == null
            || i.getDepartmentName().isBlank() ? "Unassigned" : i.getDepartmentName(), Collectors.counting()));
        var recentActivity = allInstances.stream().sorted(Comparator.comparing(AssessmentInstance::getUpdatedAt,
            Comparator.nullsLast(Comparator.reverseOrder()))).limit(8).map(i -> AssessmentInstanceDto.builder()
            .instanceId(i.getInstanceId()).campaignId(i.getCampaignId()).reference(i.getReference())
            .respondentName(i.getRespondentName()).departmentName(i.getDepartmentName()).status(i.getStatus())
            .complianceStatus(i.getComplianceStatus()).score(i.getScore()).submittedAt(i.getSubmittedAt())
            .updatedAt(i.getUpdatedAt()).build()).toList();
        long awaitingAttestation = allInstances.stream().filter(i -> "NEEDS_ATTESTATION".equals(i.getStatus())).count();
        return AssessmentStatsDto.builder()
            .questionCount(questions.count())
            .themeCount(themes.count())
            .templateCount(templates.count())
            .draftTemplates(0)
            .approvedTemplates(templates.countByAdoptedTrue())
            .adoptedTemplates(templates.countByAdoptedTrue())
            .availableTemplates(templates.countByAdoptedFalse())
            .pendingApproval(adoptions.countByStatus("PENDING_CCO_APPROVAL") + campaigns.countByStatus("PENDING_CCO_APPROVAL"))
            .campaignCount(campaigns.count())
            .activeCampaigns(campaigns.countByStatus("LAUNCHED"))
            .instanceCount(instances.count())
            .pendingInstances(instances.countByStatus("PENDING") + instances.countByStatus("IN_PROGRESS"))
            .submittedInstances(instances.countByStatusIn(List.of("SUBMITTED", "RESUBMITTED")))
            .reviewQueue(instances.countByStatusIn(List.of("SUBMITTED", "RESUBMITTED", "UNDER_REVIEW", "CLARIFICATION_REQUESTED")))
            .awaitingAttestation(awaitingAttestationReview)
            .awaitingAttestationReview(awaitingAttestationReview)
            .awaitingFinalApproval(awaitingFinalApproval)
            .completedInstances(instances.countByStatusIn(List.of("FINALISED", "CLOSED")))
            .overdueInstances(overdue)
            .complianceGaps(gaps)
            .outstandingRemediation(outstandingAssessmentFindings(responseRows))
            .byComplianceStatus(byComplianceStatus)
            .byDepartment(byDepartment)
            .recentActivity(recentActivity)
            .build();
    }

    private long outstandingAssessmentFindings(List<AssessmentResponse> responseRows) {
        List<Long> ids = responseRows.stream().map(AssessmentResponse::getFindingId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return 0;
        return findings.findAllById(ids).stream().map(Finding::getStatus)
            .filter(s -> List.of("Open", "In Remediation", "Remediated").contains(s)).count();
    }
}
