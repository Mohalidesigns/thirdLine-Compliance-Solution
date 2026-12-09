package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentInstanceDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentResponseDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.SaveResponsesRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentCampaign;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentCampaignRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentResponseRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import com.atheris.compliance.tenant.backend.shared.util.NotificationConstants;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AssessmentInstanceService {

    private static final List<String> EDITABLE = List.of("PENDING", "IN_PROGRESS", "CHANGES_REQUESTED");

    private final AssessmentInstanceRepository instances;
    private final AssessmentResponseRepository responses;
    private final AssessmentCampaignRepository campaigns;
    private final AssessmentTemplateRepository templates;
    private final AssessmentQuestionRepository questions;
    private final AssessmentScoringService scoring;
    private final NotificationService notifications;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Page<AssessmentInstanceDto> search(String q, String status, Long campaignId, Integer respondentUserId,
                                              Integer currentUserId, boolean mine, int page, int size) {
        Specification<AssessmentInstance> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                ps.add(cb.like(cb.lower(cb.coalesce(root.get("reference"), "")), "%" + q.trim().toLowerCase() + "%"));
            }
            if (status != null && !status.isBlank()) ps.add(cb.equal(root.get("status"), status));
            if (campaignId != null) ps.add(cb.equal(root.get("campaignId"), campaignId));
            if (respondentUserId != null) ps.add(cb.equal(root.get("respondentUserId"), respondentUserId));
            if (mine && currentUserId != null) ps.add(cb.equal(root.get("respondentUserId"), currentUserId));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<AssessmentInstance> rows = instances.findAll(spec,
            PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "instanceId")));
        return rows.map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public AssessmentInstanceDto get(Long id) {
        AssessmentInstance inst = load(id);
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto start(Long id, User u) {
        AssessmentInstance inst = load(id);
        if ("PENDING".equals(inst.getStatus())) {
            inst.setStatus("IN_PROGRESS");
            instances.save(inst);
        }
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto saveResponses(Long id, SaveResponsesRequest req, User u) {
        AssessmentInstance inst = load(id);
        requireEditable(inst);
        if (req.getResponses() == null || req.getResponses().isEmpty()) {
            return toDetail(inst);
        }
        Map<Long, AssessmentResponse> byQuestion = new HashMap<>();
        for (AssessmentResponse r : responses.findByInstanceIdOrderByOrdinalAsc(id)) byQuestion.put(r.getQuestionId(), r);
        Instant now = Instant.now();
        for (SaveResponsesRequest.ResponseItem item : req.getResponses()) {
            if (item.getQuestionId() == null) continue;
            AssessmentResponse r = byQuestion.get(item.getQuestionId());
            if (r == null) continue;
            r.setResponseValue(item.getResponseValue());
            r.setComment(item.getComment());
            r.setNotApplicable(item.getNotApplicable() != null && item.getNotApplicable());
            r.setNaJustification(item.getNaJustification());
            r.setValidationStatus("PENDING");
            r.setRespondedByUserId(u == null ? null : u.getUserId());
            r.setRespondedByName(u == null ? null : u.getFullName());
            r.setRespondedAt(now);
        }
        responses.saveAll(byQuestion.values());
        if ("PENDING".equals(inst.getStatus())) inst.setStatus("IN_PROGRESS");
        inst.setCompletionPct(completion(id));
        instances.save(inst);
        audit.logCurrentUser("assessment_responses_saved", "assessment_instance", id,
            Map.of("count", req.getResponses().size()));
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto submit(Long id, User u, boolean attest, String attestationStatement) {
        AssessmentInstance inst = load(id);
        requireEditable(inst);
        List<AssessmentResponse> rows = responses.findByInstanceIdOrderByOrdinalAsc(id);
        List<String> missing = mandatoryUnanswered(rows);
        if (!missing.isEmpty()) {
            throw ApiException.badRequest("mandatory_incomplete",
                missing.size() + " mandatory question(s) are unanswered");
        }
        inst.setStatus("SUBMITTED");
        inst.setSubmittedAt(Instant.now());
        inst.setSubmittedByName(u == null ? null : u.getFullName());
        inst.setCompletionPct(completion(id));
        AssessmentScoringService.Result result = scoring.evaluate(toResponseDtos(rows), scoringConfig(inst));
        inst.setScore(result.score());
        inst.setComplianceStatus(result.complianceStatus());
        if (attest && attestationStatement != null && !attestationStatement.isBlank()) {
            inst.setAttested(true);
            inst.setAttestedByName(u == null ? null : u.getFullName());
            inst.setAttestedAt(Instant.now());
            inst.setAttestationStatement(attestationStatement.trim());
        }
        instances.save(inst);
        audit.logCurrentUser("assessment_submitted", "assessment_instance", id,
            Map.of("score", result.score(), "status", result.complianceStatus(), "attested", inst.getAttested()));
        notifyReviewers(inst);
        return toDetail(inst);
    }

    private void notifyReviewers(AssessmentInstance inst) {
        notifications.notifyRole(AppRole.CCO, NotificationConstants.CATEGORY_ASSESSMENTS,
            NotificationConstants.SEVERITY_MEDIUM,
            "Assessment submitted: " + safe(inst.getReference()), "/assessments?tab=reviews");
    }

    private List<String> mandatoryUnanswered(List<AssessmentResponse> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Long, AssessmentQuestion> byId = new HashMap<>();
        for (AssessmentQuestion q : questions.findByQuestionIdIn(rows.stream().map(AssessmentResponse::getQuestionId).toList())) {
            byId.put(q.getQuestionId(), q);
        }
        List<String> missing = new ArrayList<>();
        for (AssessmentResponse r : rows) {
            AssessmentQuestion q = byId.get(r.getQuestionId());
            boolean mandatory = q == null || q.getIsMandatory() == null || q.getIsMandatory();
            if (!mandatory) continue;
            if (Boolean.TRUE.equals(r.getNotApplicable())) {
                if (r.getNaJustification() == null || r.getNaJustification().isBlank()) {
                    missing.add(r.getQuestionId().toString());
                }
                continue;
            }
            if (r.getResponseValue() == null || r.getResponseValue().isBlank()) {
                missing.add(r.getQuestionId().toString());
            }
        }
        return missing;
    }

    private BigDecimal completion(Long instanceId) {
        List<AssessmentResponse> rows = responses.findByInstanceIdOrderByOrdinalAsc(instanceId);
        if (rows.isEmpty()) return BigDecimal.ZERO;
        long answered = rows.stream().filter(r -> Boolean.TRUE.equals(r.getNotApplicable())
            || (r.getResponseValue() != null && !r.getResponseValue().isBlank())).count();
        return BigDecimal.valueOf(answered * 100.0 / rows.size()).setScale(2, RoundingMode.HALF_UP);
    }

    private AssessmentInstance load(Long id) {
        return instances.findById(id).orElseThrow(() -> ApiException.notFound("Assessment not found: " + id));
    }

    private void requireEditable(AssessmentInstance inst) {
        if (!EDITABLE.contains(inst.getStatus())) {
            throw ApiException.conflict("not_editable",
                "This assessment has been submitted and is read-only unless returned for rework");
        }
    }

    private Map<String, Object> scoringConfig(AssessmentInstance inst) {
        AssessmentTemplate t = templates.findById(inst.getTemplateId()).orElse(null);
        return t == null ? Map.of() : t.getScoring();
    }

    private List<AssessmentResponseDto> toResponseDtos(List<AssessmentResponse> rows) {
        return rows.stream().map(r -> AssessmentResponseDto.builder()
            .questionId(r.getQuestionId())
            .responseType(typeOf(r.getQuestionId()))
            .responseValue(r.getResponseValue())
            .notApplicable(r.getNotApplicable())
            .build()).toList();
    }

    private String typeOf(Long questionId) {
        return questions.findById(questionId).map(AssessmentQuestion::getResponseType).orElse("YES_NO");
    }

    private AssessmentInstanceDto toSummary(AssessmentInstance inst) {
        return base(inst).build();
    }

    private AssessmentInstanceDto toDetail(AssessmentInstance inst) {
        List<AssessmentResponse> rows = responses.findByInstanceIdOrderByOrdinalAsc(inst.getInstanceId());
        Map<Long, AssessmentQuestion> byId = new HashMap<>();
        for (AssessmentQuestion q : questions.findByQuestionIdIn(rows.stream().map(AssessmentResponse::getQuestionId).toList())) {
            byId.put(q.getQuestionId(), q);
        }
        List<AssessmentResponseDto> dtos = new ArrayList<>();
        for (AssessmentResponse r : rows) {
            AssessmentQuestion q = byId.get(r.getQuestionId());
            dtos.add(AssessmentResponseDto.builder()
                .responseId(r.getResponseId())
                .questionId(r.getQuestionId())
                .code(q == null ? null : q.getCode())
                .questionText(q == null ? null : q.getText())
                .responseType(q == null ? "YES_NO" : q.getResponseType())
                .section(r.getSection())
                .ordinal(r.getOrdinal())
                .isMandatory(q == null || q.getIsMandatory() == null || q.getIsMandatory())
                .evidenceRequired(q != null && Boolean.TRUE.equals(q.getEvidenceRequired()))
                .responseValue(r.getResponseValue())
                .comment(r.getComment())
                .notApplicable(r.getNotApplicable())
                .naJustification(r.getNaJustification())
                .validationStatus(r.getValidationStatus())
                .reviewerComment(r.getReviewerComment())
                .respondedAt(r.getRespondedAt())
                .build());
        }
        long answered = rows.stream().filter(r -> Boolean.TRUE.equals(r.getNotApplicable())
            || (r.getResponseValue() != null && !r.getResponseValue().isBlank())).count();
        return base(inst)
            .totalQuestions((long) rows.size())
            .answeredQuestions(answered)
            .responses(dtos)
            .build();
    }

    private AssessmentInstanceDto.AssessmentInstanceDtoBuilder base(AssessmentInstance inst) {
        AssessmentCampaign c = campaigns.findById(inst.getCampaignId()).orElse(null);
        AssessmentTemplate t = templates.findById(inst.getTemplateId()).orElse(null);
        return AssessmentInstanceDto.builder()
            .instanceId(inst.getInstanceId())
            .campaignId(inst.getCampaignId())
            .campaignName(c == null ? null : c.getName())
            .templateId(inst.getTemplateId())
            .templateName(t == null ? null : t.getName())
            .templateVersion(inst.getTemplateVersion())
            .reference(inst.getReference())
            .respondentUserId(inst.getRespondentUserId())
            .respondentName(inst.getRespondentName())
            .departmentId(inst.getDepartmentId())
            .departmentName(inst.getDepartmentName())
            .teamId(inst.getTeamId())
            .status(inst.getStatus())
            .score(inst.getScore())
            .complianceStatus(inst.getComplianceStatus())
            .completionPct(inst.getCompletionPct())
            .submittedAt(inst.getSubmittedAt())
            .submittedByName(inst.getSubmittedByName())
            .attested(inst.getAttested())
            .attestedByName(inst.getAttestedByName())
            .attestedAt(inst.getAttestedAt())
            .attestationStatement(inst.getAttestationStatement())
            .reviewedAt(inst.getReviewedAt())
            .reviewedByUserId(inst.getReviewedByUserId())
            .reviewDecision(inst.getReviewDecision())
            .reviewNotes(inst.getReviewNotes())
            .closedAt(inst.getClosedAt())
            .createdAt(inst.getCreatedAt())
            .updatedAt(inst.getUpdatedAt());
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
