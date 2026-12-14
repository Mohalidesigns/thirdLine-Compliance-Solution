package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentInstanceDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentEvidenceDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentGapDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentReportDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentResponseDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AttestationRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.InstanceDecisionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentApproval;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentAttestation;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponseHistory;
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
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentApprovalRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentAttestationRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentResponseHistoryRepository;
import com.atheris.compliance.tenant.backend.modules.users.service.ScreenAccessService;
import com.atheris.compliance.tenant.backend.modules.users.service.ScopeService;
import com.atheris.compliance.tenant.backend.modules.evidence.entity.EvidenceFile;
import com.atheris.compliance.tenant.backend.modules.evidence.repository.EvidenceFileRepository;
import com.atheris.compliance.tenant.backend.modules.findings.dto.FindingRaisedResponse;
import com.atheris.compliance.tenant.backend.modules.findings.dto.RaiseFindingRequest;
import com.atheris.compliance.tenant.backend.modules.findings.service.FindingService;
import com.atheris.compliance.tenant.backend.modules.findings.repository.FindingRepository;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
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
import java.util.Set;
import java.util.stream.Collectors;
import java.time.LocalDate;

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
    private final AssessmentApprovalRepository approvals;
    private final AssessmentAttestationRepository attestations;
    private final EvidenceFileRepository evidenceFiles;
    private final FindingService findingService;
    private final FindingRepository findingRepository;
    private final AssessmentResponseHistoryRepository responseHistory;
    private final ScreenAccessService screenAccess;
    private final ScopeService scopeService;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public Page<AssessmentInstanceDto> search(String q, String status, Long campaignId, Integer respondentUserId,
                                               User actor, boolean mine, int page, int size) {
        if (actor == null) throw ApiException.forbidden("Assessment access is required");
        Integer currentUserId = actor.getUserId();
        boolean broadRead = screenAccess.canView(actor, com.atheris.compliance.tenant.backend.shared.rbac.Screen.ASSESSMENTS)
            && "ORGANISATION".equalsIgnoreCase(actor.getScope());
        Specification<AssessmentInstance> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                ps.add(cb.like(cb.lower(cb.coalesce(root.get("reference"), "")), "%" + q.trim().toLowerCase() + "%"));
            }
            if (status != null && !status.isBlank()) ps.add(cb.equal(root.get("status"), status));
            if (campaignId != null) ps.add(cb.equal(root.get("campaignId"), campaignId));
            if (respondentUserId != null) ps.add(cb.equal(root.get("respondentUserId"), respondentUserId));
        if (mine || !broadRead) ps.add(cb.or(cb.equal(root.get("respondentUserId"), currentUserId), cb.equal(root.get("attestorUserId"), currentUserId), cb.equal(root.get("campaignId"), campaigns.findFirstByCreatedByUserId(currentUserId).map(AssessmentCampaign::getCampaignId).orElse(-1L))));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<AssessmentInstance> rows = instances.findAll(spec,
            PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "instanceId")));
        List<AssessmentInstanceDto> content = rows.getContent().stream()
            .filter(i -> broadRead || scopeService.inScope(currentUserId, i.getDepartmentId(), i.getTeamId()))
            .map(this::toSummary).toList();
        return new org.springframework.data.domain.PageImpl<>(content, rows.getPageable(), rows.getTotalElements());
    }

    @Transactional(readOnly = true)
    public AssessmentInstanceDto get(Long id, User user) {
        AssessmentInstance inst = load(id);
        requireReadable(inst, user);
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto start(Long id, User u) {
        AssessmentInstance inst = load(id);
        requireRespondent(inst, u);
        if ("PENDING".equals(inst.getStatus())) {
            inst.setStatus("IN_PROGRESS");
            instances.save(inst);
            audit.logCurrentUser("assessment_started", "assessment_instance", id, Map.of());
        }
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto saveResponses(Long id, SaveResponsesRequest req, User u) {
        AssessmentInstance inst = load(id);
        requireRespondent(inst, u);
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
            AssessmentQuestion question = questions.findById(r.getQuestionId()).orElse(null);
            if (question != null && Boolean.TRUE.equals(question.getCommentRequired())
                    && (item.getComment() == null || item.getComment().isBlank())) {
                throw ApiException.badRequest("comment_required", "A comment is required for question " + safe(question.getCode()));
            }
            if (!java.util.Objects.equals(r.getResponseValue(), item.getResponseValue())
                    || !java.util.Objects.equals(r.getComment(), item.getComment())
                    || !java.util.Objects.equals(r.getNotApplicable(), item.getNotApplicable())
                    || !java.util.Objects.equals(r.getNaJustification(), item.getNaJustification())) {
                responseHistory.save(AssessmentResponseHistory.builder().responseId(r.getResponseId())
                    .responseValue(r.getResponseValue()).comment(r.getComment()).notApplicable(r.getNotApplicable())
                    .naJustification(r.getNaJustification()).changedByUserId(u == null ? null : u.getUserId())
                    .changedByName(u == null ? null : u.getFullName()).changedAt(now).build());
            }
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
        requireRespondent(inst, u);
        requireEditable(inst);
        List<AssessmentResponse> rows = responses.findByInstanceIdOrderByOrdinalAsc(id);
        if (rows.isEmpty()) throw ApiException.badRequest("questions_required", "An assessment without questions cannot be submitted");
        AssessmentCampaign campaign = campaigns.findById(inst.getCampaignId()).orElse(null);
        Map<String, Object> settings = campaign == null ? inst.getSettingsSnapshot() : campaign.getSettings();
        boolean partialAllowed = Boolean.TRUE.equals(setting(settings, "partialCompletionAllowed"));
        List<String> missing = mandatoryUnanswered(rows, inst);
        if (!partialAllowed && !missing.isEmpty()) {
            throw ApiException.badRequest("mandatory_incomplete",
                missing.size() + " mandatory question(s) are unanswered");
        }
        Map<Long, AssessmentQuestion> submissionQuestions = questions.findByQuestionIdIn(
            rows.stream().map(AssessmentResponse::getQuestionId).distinct().toList()).stream()
            .collect(Collectors.toMap(AssessmentQuestion::getQuestionId, q -> q));
        Set<Long> evidencedResponses = evidenceFiles.findBySourceTypeInAndSourceIdIn(List.of("assessment_response"),
            rows.stream().map(AssessmentResponse::getResponseId).toList()).stream().map(EvidenceFile::getSourceId).collect(Collectors.toSet());
        List<Long> evidenceRequiredWithoutFile = rows.stream()
            .filter(r -> {
                AssessmentQuestion q = submissionQuestions.get(r.getQuestionId());
                boolean required = r.getEvidenceRequiredSnapshot() != null ? r.getEvidenceRequiredSnapshot()
                    : q != null && Boolean.TRUE.equals(q.getEvidenceRequired());
                required = required || Boolean.TRUE.equals(setting(settings, "evidenceRequired"));
                return required
                    && !Boolean.TRUE.equals(r.getNotApplicable())
                    && !evidencedResponses.contains(r.getResponseId());
            }).map(AssessmentResponse::getQuestionId).toList();
        if (!evidenceRequiredWithoutFile.isEmpty()) {
            throw ApiException.badRequest("evidence_required", evidenceRequiredWithoutFile.size() + " question(s) require supporting evidence");
        }
        if (attest && (attestationStatement == null || attestationStatement.isBlank())) {
            throw ApiException.badRequest("attestation_statement_required", "The attestation statement is required");
        }
        boolean attestationRequired = !Boolean.FALSE.equals(setting(settings, "attestationRequired"));
        if (!attestationRequired && "PENDING".equals(inst.getStatus())) inst.setStatus("IN_PROGRESS");
        if (attestationRequired && "SUBMITTED".equals(inst.getStatus()) && !"REJECTED".equals(inst.getReviewDecision())) {
            throw ApiException.conflict("already_submitted", "This self-assessment has already been submitted and is in the review workflow");
        }
        List<AssessmentApproval> attestationReviews = approvals.findBySubjectTypeAndSubjectIdOrderByDecidedAtDesc("INSTANCE", id).stream()
            .filter(a -> "MANAGEMENT_ATTESTATION".equals(a.getStage())).toList();
        boolean acceptedAttestation = !attestationReviews.isEmpty() && "ACCEPTED".equals(attestationReviews.get(0).getDecision());
        if (attestationRequired && !acceptedAttestation) {
            inst.setStatus("NEEDS_ATTESTATION");
            inst.setCompletionPct(completion(id));
            instances.save(inst);
            audit.logCurrentUser("assessment_responses_completed", "assessment_instance", id,
                Map.of("stage", "NEEDS_ATTESTATION"));
            return toDetail(inst);
        }
        if (campaign != null && campaign.getResponseDeadline() != null && campaign.getResponseDeadline().isBefore(LocalDate.now())) {
            throw ApiException.conflict("deadline_passed", "The response deadline has passed; contact the assessment administrator");
        }
        inst.setStatus(inst.getSubmittedAt() == null ? "SUBMITTED" : "RESUBMITTED");
        inst.setSubmittedAt(Instant.now());
        inst.setSubmittedByName(u == null ? null : u.getFullName());
        inst.setCompletionPct(completion(id));
        AssessmentScoringService.Result result = scoring.evaluate(toResponseDtos(rows), scoringConfig(inst));
        inst.setScore(result.score());
        inst.setComplianceStatus(result.complianceStatus());
        inst.setAttested(acceptedAttestation);
        if (Boolean.TRUE.equals(inst.getAttested())) {
            AssessmentAttestation latest = attestations.findByInstanceIdOrderByConfirmedAtDesc(id).get(0);
            inst.setAttestedByName(latest.getAttestedByName());
            inst.setAttestedAt(latest.getConfirmedAt());
            inst.setAttestationStatement(latest.getStatement());
        }
        instances.save(inst);
        audit.logCurrentUser("assessment_submitted", "assessment_instance", id,
            Map.of("score", result.score(), "status", result.complianceStatus(), "attested", inst.getAttested()));
        notifyReviewers(inst);
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto attest(Long id, AttestationRequest req, User u) {
        AssessmentInstance inst = load(id);
        requireAttestor(inst, u);
        if (!List.of("PENDING", "IN_PROGRESS", "CHANGES_REQUESTED", "RETURNED_FOR_REWORK", "CLARIFICATION_REQUESTED", "NEEDS_ATTESTATION").contains(inst.getStatus())) {
            throw ApiException.conflict("invalid_attestation_stage", "This assessment cannot be attested at its current stage");
        }
        if ("NEEDS_ATTESTATION".equals(inst.getStatus()) && !attestations.findByInstanceIdOrderByConfirmedAtDesc(id).isEmpty()) {
            throw ApiException.conflict("attestation_under_review", "An attestation is already awaiting approval");
        }
        if (!"NEEDS_ATTESTATION".equals(inst.getStatus())) {
            throw ApiException.conflict("attestation_stage_required", "The assessment must be submitted before it can be attested");
        }
        if (req == null || req.getStatement() == null || req.getStatement().isBlank()) {
            throw ApiException.badRequest("attestation_statement_required", "The attestation statement is required");
        }
        recordAttestation(inst, u, req.getStatement(), req.getRoleDesignation());
        inst.setAttested(false);
        inst.setStatus("NEEDS_ATTESTATION");
        instances.save(inst);
        AssessmentAttestation saved = attestations.findByInstanceIdOrderByConfirmedAtDesc(id).get(0);
        AssessmentApproval submittedAttestation = approval(id, "MANAGEMENT_ATTESTATION", inst.getTemplateVersion(), "SUBMITTED",
            req.getRoleDesignation(), inst.getStatus(), inst.getStatus(), u);
        submittedAttestation.setRelatedEntityId(saved.getAttestationId());
        approvals.save(submittedAttestation);
        audit.logCurrentUser("assessment_attested", "assessment_instance", id,
            Map.of("version", inst.getTemplateVersion()));
        notifyReviewers(inst);
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto reviewAttestation(Long id, InstanceDecisionRequest req, User reviewer) {
        AssessmentInstance inst = load(id);
        if (reviewer == null || !screenAccess.canWrite(reviewer, com.atheris.compliance.tenant.backend.shared.rbac.Screen.ASSESSMENTS)) {
            throw ApiException.forbidden("Assessment write access is required to review an attestation");
        }
        if (!"NEEDS_ATTESTATION".equals(inst.getStatus())) {
            throw ApiException.conflict("not_pending_attestation", "This assessment is not waiting for a respondent attestation");
        }
        String decision = normalizedDecision(req == null ? null : req.getDecision());
        if (!List.of("ACCEPTED", "RETURNED_FOR_REWORK", "REJECTED").contains(decision)) {
            throw ApiException.badRequest("invalid_decision", "Decision must be ACCEPTED, RETURNED_FOR_REWORK or REJECTED");
        }
        if (!"ACCEPTED".equals(decision) && (req.getNotes() == null || req.getNotes().isBlank())) {
            throw ApiException.badRequest("decision_notes_required", "A comment is required for this decision");
        }
        AssessmentApproval submittedAttestation = approvals.findBySubjectTypeAndSubjectIdOrderByDecidedAtDesc("INSTANCE", id).stream()
            .filter(a -> "MANAGEMENT_ATTESTATION".equals(a.getStage()) && "SUBMITTED".equals(a.getDecision()))
            .findFirst().orElseThrow(() -> ApiException.conflict("attestation_missing", "No attestation is awaiting review"));
        String previous = inst.getStatus();
        String next = "ACCEPTED".equals(decision) ? "IN_PROGRESS"
            : "REJECTED".equals(decision) ? "REJECTED" : "IN_PROGRESS";
        if ("ACCEPTED".equals(decision)) {
            var latest = attestations.findById(submittedAttestation.getRelatedEntityId())
                .orElseThrow(() -> ApiException.conflict("attestation_missing", "No attestation was recorded"));
            inst.setAttested(true);
            inst.setAttestedByName(latest.getAttestedByName());
            inst.setAttestedAt(latest.getConfirmedAt());
            inst.setAttestationStatement(latest.getStatement());
        } else {
            inst.setAttested(false);
            inst.setAttestationStatement(req.getNotes().trim());
            AssessmentApproval returnedAttestation = approval(id, "MANAGEMENT_ATTESTATION", inst.getTemplateVersion(), decision,
                req.getNotes(), previous, next, reviewer);
            returnedAttestation.setRelatedEntityId(submittedAttestation.getRelatedEntityId());
            approvals.save(returnedAttestation);
        }
        inst.setStatus(next);
        inst.setReviewedAt(Instant.now());
        inst.setReviewedByUserId(reviewer.getUserId());
        inst.setReviewedByName(reviewer.getFullName());
        inst.setReviewDecision(decision);
        inst.setReviewNotes(req.getNotes());
        instances.save(inst);
        approvals.save(approval(id, "MANAGEMENT_ATTESTATION", inst.getTemplateVersion(), decision,
            req.getNotes(), previous, next, reviewer));
        if ("ACCEPTED".equals(decision)) {
            AssessmentApproval acceptedAttestation = approval(id, "MANAGEMENT_ATTESTATION", inst.getTemplateVersion(), "ACCEPTED",
                req.getNotes(), previous, next, reviewer);
            acceptedAttestation.setRelatedEntityId(submittedAttestation.getRelatedEntityId());
            approvals.save(acceptedAttestation);
        }
        audit.logCurrentUser("assessment_attestation_" + decision.toLowerCase(), "assessment_instance", id,
            Map.of("previousState", previous, "nextState", next));
        return toDetail(inst);
    }

    private void recordAttestation(AssessmentInstance inst, User u, String statement, String role) {
        attestations.save(AssessmentAttestation.builder()
            .instanceId(inst.getInstanceId()).assessmentVersion(inst.getTemplateVersion())
            .attestedByUserId(u == null ? null : u.getUserId()).attestedByName(u == null ? null : u.getFullName())
            .roleDesignation(role).statement(statement.trim()).build());
    }

    @Transactional(readOnly = true)
    public Page<AssessmentInstanceDto> reviewQueue(String q, int page, int size) {
        Specification<AssessmentInstance> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(root.get("status").in(List.of("SUBMITTED", "RESUBMITTED", "UNDER_REVIEW", "CLARIFICATION_REQUESTED")));
            if (q != null && !q.isBlank()) ps.add(cb.like(cb.lower(cb.coalesce(root.get("reference"), "")), "%" + q.trim().toLowerCase() + "%"));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return instances.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200),
            Sort.by(Sort.Direction.DESC, "submittedAt"))).map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public Page<AssessmentInstanceDto> reviewQueue(String q, User user, int page, int size) {
        if (user == null || !screenAccess.canWrite(user, com.atheris.compliance.tenant.backend.shared.rbac.Screen.ASSESSMENTS)) {
            throw ApiException.forbidden("Assessment review access is required");
        }
        return reviewQueue(q, page, size);
    }

    @Transactional(readOnly = true)
    public Page<AssessmentInstanceDto> completedHistory(String q, Long campaignId, int page, int size) {
        Specification<AssessmentInstance> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("status").in(List.of("FINALISED", "CLOSED", "REJECTED")));
            if (campaignId != null) predicates.add(cb.equal(root.get("campaignId"), campaignId));
            if (q != null && !q.isBlank()) predicates.add(cb.like(cb.lower(cb.coalesce(root.get("reference"), "")), "%" + q.trim().toLowerCase() + "%"));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return instances.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200),
            Sort.by(Sort.Direction.DESC, "closedAt"))).map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public Page<AssessmentInstanceDto> completedHistory(String q, Long campaignId, User user, int page, int size) {
        Page<AssessmentInstanceDto> result = completedHistory(q, campaignId, page, size);
        if (user == null) throw ApiException.forbidden("Assessment access is required");
        if (screenAccess.canView(user, com.atheris.compliance.tenant.backend.shared.rbac.Screen.ASSESSMENTS)
                && "ORGANISATION".equalsIgnoreCase(user.getScope())) return result;
        List<AssessmentInstanceDto> content = result.getContent().stream()
            .filter(i -> user.getUserId().equals(i.getRespondentUserId()) || user.getUserId().equals(i.getAttestorUserId()))
            .filter(i -> scopeService.inScope(user.getUserId(), i.getDepartmentId(), i.getTeamId())).toList();
        return new org.springframework.data.domain.PageImpl<>(content, result.getPageable(), content.size());
    }

    @Transactional
    public AssessmentInstanceDto decideReview(Long id, InstanceDecisionRequest req, User reviewer) {
        AssessmentInstance inst = load(id);
        if (reviewer == null || !screenAccess.canWrite(reviewer, com.atheris.compliance.tenant.backend.shared.rbac.Screen.ASSESSMENTS)) {
            throw ApiException.forbidden("Assessment write access is required to review responses");
        }
        if ("NEEDS_ATTESTATION".equals(inst.getStatus())) {
            return reviewAttestation(id, req, reviewer);
        }
        if (!List.of("SUBMITTED", "RESUBMITTED", "UNDER_REVIEW", "CLARIFICATION_REQUESTED").contains(inst.getStatus())) {
            throw ApiException.conflict("not_awaiting_review", "Assessment is not awaiting compliance review");
        }
        String decision = normalizedDecision(req == null ? null : req.getDecision());
        if ("REQUEST_CHANGES".equals(decision)) decision = "CHALLENGE";
        if (!List.of("ACCEPTED", "CHALLENGE", "RETURNED_FOR_REWORK", "RECOMMENDED").contains(decision)) {
            throw ApiException.badRequest("invalid_decision", "Decision must be ACCEPTED, CHALLENGE, RETURNED_FOR_REWORK or RECOMMENDED");
        }
        if (!"ACCEPTED".equals(decision) && (req.getNotes() == null || req.getNotes().isBlank())
                && (req.getResponses() == null || req.getResponses().stream().noneMatch(x -> x.getComment() != null && !x.getComment().isBlank()))) {
            throw ApiException.badRequest("review_comments_required", "Provide comments for a challenge or rework request");
        }
        List<AssessmentResponse> responseRows = responses.findByInstanceIdOrderByOrdinalAsc(id);
        Map<Long, AssessmentResponse> byId = responseRows.stream().collect(Collectors.toMap(AssessmentResponse::getResponseId, r -> r));
        if (req.getResponses() != null) {
            for (InstanceDecisionRequest.ResponseReview review : req.getResponses()) {
                AssessmentResponse response = byId.get(review.getResponseId());
                if (response == null) throw ApiException.badRequest("response_not_in_assessment", "A response does not belong to this assessment");
                boolean changed = review.getDecision() != null || review.getComment() != null;
                if (changed) responseHistory.save(AssessmentResponseHistory.builder().responseId(response.getResponseId())
                    .responseValue(response.getResponseValue()).comment(response.getComment()).notApplicable(response.getNotApplicable())
                    .naJustification(response.getNaJustification()).reviewerComment(response.getReviewerComment())
                    .validationStatus(response.getValidationStatus()).changedByUserId(reviewer.getUserId())
                    .changedByName(reviewer.getFullName()).changedAt(Instant.now()).build());
                String itemDecision = normalizedDecision(review.getDecision());
                if ("ACCEPTED".equals(itemDecision)) response.setValidationStatus("ACCEPTED");
                else if ("CHALLENGE".equals(itemDecision) || "REQUEST_CHANGES".equals(itemDecision)) response.setValidationStatus("CHALLENGED");
                if (review.getComment() != null) response.setReviewerComment(review.getComment().trim());
            }
            responses.saveAll(responseRows);
        }
        if ("RECOMMENDED".equals(decision) && responseRows.stream().anyMatch(r -> !"ACCEPTED".equals(r.getValidationStatus()))) {
            throw ApiException.conflict("responses_not_reviewed", "Accept each response before recommending the assessment outcome");
        }
        String previous = inst.getStatus();
        inst.setReviewedAt(Instant.now());
        inst.setReviewedByUserId(reviewer.getUserId());
        inst.setReviewedByName(reviewer.getFullName());
        inst.setReviewDecision(decision);
        inst.setReviewNotes(req.getNotes() == null ? null : req.getNotes().trim());
        String next = switch (decision) {
            case "CHALLENGE" -> "CLARIFICATION_REQUESTED";
            case "RETURNED_FOR_REWORK" -> "RETURNED_FOR_REWORK";
            case "RECOMMENDED" -> "PENDING_FINAL_APPROVAL";
            default -> "REVIEWED";
        };
        if ("RETURNED_FOR_REWORK".equals(next) || "CLARIFICATION_REQUESTED".equals(next)) {
            responseRows.forEach(r -> r.setValidationStatus("REWORK"));
            responses.saveAll(responseRows);
        }
        inst.setStatus(next);
        instances.save(inst);
        approvals.save(approval(id, "COMPLIANCE_REVIEW", inst.getTemplateVersion(), decision,
            req.getNotes(), previous, next, reviewer));
        audit.logCurrentUser("assessment_review_" + decision.toLowerCase(), "assessment_instance", id,
            Map.of("previousState", previous, "nextState", next));
        if ("RETURNED_FOR_REWORK".equals(next) || "CLARIFICATION_REQUESTED".equals(next)) {
            if (inst.getRespondentUserId() != null) notifications.notifyUser(inst.getRespondentUserId(),
                NotificationConstants.CATEGORY_ASSESSMENTS, NotificationConstants.SEVERITY_MEDIUM,
                "Assessment needs your attention: " + safe(inst.getReference()), "/assessments?tab=assessments");
        }
        return toDetail(inst);
    }

    @Transactional
    public AssessmentInstanceDto decideFinal(Long id, InstanceDecisionRequest req, User approver) {
        AssessmentInstance inst = load(id);
        if (approver == null || !(com.atheris.compliance.tenant.backend.shared.util.AppRole.CCO.equals(approver.getRole())
                || com.atheris.compliance.tenant.backend.shared.util.AppRole.TENANT_ADMIN.equals(approver.getRole()))) {
            throw ApiException.forbidden("Final approval is restricted to the CCO or Tenant Admin");
        }
        if (!"PENDING_FINAL_APPROVAL".equals(inst.getStatus())) {
            throw ApiException.conflict("not_awaiting_final_approval", "Assessment is not awaiting final approval");
        }
        String decision = normalizedDecision(req == null ? null : req.getDecision());
        if (!List.of("APPROVED", "REJECTED", "REQUEST_REVIEW", "RETURNED_FOR_REWORK").contains(decision)) {
            throw ApiException.badRequest("invalid_decision", "Decision must be APPROVED, REJECTED, REQUEST_REVIEW or RETURNED_FOR_REWORK");
        }
        if (!"APPROVED".equals(decision) && (req.getNotes() == null || req.getNotes().isBlank())) {
            throw ApiException.badRequest("decision_notes_required", "Comments are required for this decision");
        }
        if ("APPROVED".equals(decision) && !Boolean.TRUE.equals(inst.getAttested())) {
            throw ApiException.conflict("attestation_required", "The assessment must be formally attested before final approval");
        }
        if ("APPROVED".equals(decision) && "NON_COMPLIANT".equals(inst.getComplianceStatus())
                && (req.getNotes() == null || req.getNotes().trim().length() < 10)) {
            throw ApiException.badRequest("material_gap_rationale_required", "Provide a rationale of at least 10 characters to finalise an assessment with material gaps");
        }
        String previous = inst.getStatus();
        String next = switch (decision) {
            case "APPROVED" -> "FINALISED";
            case "REJECTED" -> "REJECTED";
            case "REQUEST_REVIEW" -> "UNDER_REVIEW";
            default -> "CHANGES_REQUESTED";
        };
        inst.setStatus(next);
        inst.setReviewDecision(decision);
        inst.setReviewNotes(req.getNotes() == null ? null : req.getNotes().trim());
        inst.setReviewedByUserId(approver.getUserId());
        inst.setReviewedByName(approver.getFullName());
        inst.setReviewedAt(Instant.now());
        if ("FINALISED".equals(next)) inst.setClosedAt(Instant.now());
        instances.save(inst);
        if ("REJECTED".equals(next)) responses.findByInstanceIdOrderByOrdinalAsc(id).forEach(r -> r.setValidationStatus("REJECTED"));
        if ("FINALISED".equals(next)) responses.findByInstanceIdOrderByOrdinalAsc(id).forEach(r -> r.setValidationStatus("FINAL"));
        if ("REJECTED".equals(next) || "FINALISED".equals(next)) {
            responses.saveAll(responses.findByInstanceIdOrderByOrdinalAsc(id));
        }
        approvals.save(approval(id, "FINAL_APPROVAL", inst.getTemplateVersion(), decision,
            req.getNotes(), previous, next, approver));
        if ("FINALISED".equals(next)) {
            AssessmentCampaign campaign = campaigns.findById(inst.getCampaignId()).orElse(null);
            if (campaign != null && instances.countByCampaignIdAndStatusIn(campaign.getCampaignId(), List.of("FINALISED", "CLOSED", "REJECTED")) >= instances.countByCampaignId(campaign.getCampaignId())) {
                campaign.setStatus("COMPLETED");
                campaigns.save(campaign);
            }
        }
        audit.logCurrentUser("assessment_final_" + decision.toLowerCase(), "assessment_instance", id,
            Map.of("previousState", previous, "nextState", next));
        return toDetail(inst);
    }

    private AssessmentApproval approval(Long id, String stage, Integer version, String decision, String notes,
                                        String previous, String next, User user) {
        return AssessmentApproval.builder().subjectType("INSTANCE").subjectId(id).stage(stage)
            .versionReviewed(version).decision(decision).comments(notes).previousState(previous).nextState(next)
            .decidedByUserId(user == null ? null : user.getUserId())
            .decidedByName(user == null ? null : user.getFullName()).decidedAt(Instant.now()).build();
    }

    @Transactional
    public AssessmentGapDto convertGap(Long responseId, User user) {
        AssessmentResponse response = responses.findById(responseId)
            .orElseThrow(() -> ApiException.notFound("Assessment response not found: " + responseId));
        AssessmentInstance inst = load(response.getInstanceId());
        if (!List.of("FINALISED", "CLOSED").contains(inst.getStatus())) {
            throw ApiException.conflict("assessment_not_finalised", "Finalise the assessment before raising a gap finding");
        }
        if (Boolean.TRUE.equals(response.getGapConverted()) && response.getFindingId() != null) {
            throw ApiException.conflict("gap_already_converted", "This gap already has a finding");
        }
        AssessmentQuestion question = questions.findById(response.getQuestionId())
            .orElseThrow(() -> ApiException.notFound("Assessment question not found"));
        if (question.getLinkedObligationId() == null) {
            throw ApiException.badRequest("obligation_required", "Link the question to an obligation before converting it to a gap finding");
        }
        String findingDescription = "Assessment gap " + safe(inst.getReference()) + ": " + question.getText()
            + " Response: " + safe(response.getResponseValue())
            + (response.getComment() == null || response.getComment().isBlank() ? "" : " — " + response.getComment());
        RaiseFindingRequest findingRequest = new RaiseFindingRequest();
        findingRequest.setFindingType("Gap");
        findingRequest.setSeverity("High");
        findingRequest.setDescription(findingDescription);
        findingRequest.setLinkedObligationId(question.getLinkedObligationId());
        findingRequest.setRemediationDeadline(LocalDate.now().plusDays(14));
        try {
            if (findingRepository.findAll().stream().anyMatch(f -> f.getDescription() != null && f.getDescription().equals(findingDescription))) {
                throw ApiException.conflict("gap_finding_exists", "A finding for this assessment gap already exists");
            }
        } catch (ApiException e) {
            throw e;
        }
        FindingRaisedResponse raised = findingService.manualRaise(findingRequest, user.getUserId());
        response.setGapConverted(true);
        response.setFindingId(raised.getFindingId());
        responses.save(response);
        audit.logCurrentUser("assessment_gap_converted", "assessment_instance", inst.getInstanceId(),
            Map.of("responseId", responseId, "findingId", raised.getFindingId()));
        return gapDto(inst, response, question, raised.getFindingId(), raised.getStatus());
    }

    @Transactional(readOnly = true)
    public AssessmentReportDto report(Long campaignId) {
        AssessmentCampaign campaign = campaignId == null ? null : campaigns.findById(campaignId)
            .orElseThrow(() -> ApiException.notFound("Campaign not found: " + campaignId));
        List<AssessmentInstance> rows = campaignId == null ? instances.findAll() : instances.findByCampaignIdOrderByInstanceIdAsc(campaignId);
        List<AssessmentInstanceDto> dtos = rows.stream().map(this::toSummary).toList();
        List<Long> ids = rows.stream().map(AssessmentInstance::getInstanceId).toList();
        Map<Long, AssessmentCampaign> campaignById = campaigns.findAllById(rows.stream().map(AssessmentInstance::getCampaignId).distinct().toList())
            .stream().collect(Collectors.toMap(AssessmentCampaign::getCampaignId, c -> c));
        List<AssessmentResponse> responseRows = ids.isEmpty() ? List.of() : responses.findByInstanceIdInOrderByInstanceIdAscOrdinalAsc(ids);
        Set<Long> reportableInstanceIds = rows.stream().filter(i -> List.of("REVIEWED", "PENDING_FINAL_APPROVAL", "FINALISED", "CLOSED").contains(i.getStatus()))
            .map(AssessmentInstance::getInstanceId).collect(Collectors.toSet());
        Set<Long> failedResponseIds = responseRows.stream().filter(r -> reportableInstanceIds.contains(r.getInstanceId()))
            .filter(this::isGap).map(AssessmentResponse::getResponseId).collect(Collectors.toSet());
        List<AssessmentQuestion> qs = responseRows.isEmpty() ? List.of()
            : questions.findByQuestionIdIn(responseRows.stream().map(AssessmentResponse::getQuestionId).distinct().toList());
        Map<Long, AssessmentQuestion> questionById = qs.stream().collect(Collectors.toMap(AssessmentQuestion::getQuestionId, q -> q));
        Map<Long, AssessmentInstance> instanceById = rows.stream().collect(Collectors.toMap(AssessmentInstance::getInstanceId, i -> i));
        List<Long> findingIds = responseRows.stream().map(AssessmentResponse::getFindingId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> findingStatuses = findingIds.isEmpty() ? Map.of() : findingRepository.findAllById(findingIds).stream()
            .collect(Collectors.toMap(f -> f.getFindingId(), f -> f.getStatus()));
        List<AssessmentGapDto> gaps = responseRows.stream().filter(r -> failedResponseIds.contains(r.getResponseId())
                && questionById.get(r.getQuestionId()) != null)
            .map(r -> gapDto(instanceById.get(r.getInstanceId()), r, questionById.get(r.getQuestionId()),
                r.getFindingId(), findingStatuses.get(r.getFindingId()))).toList();
        List<Long> responseIds = responseRows.stream().map(AssessmentResponse::getResponseId).toList();
        List<EvidenceFile> files = new ArrayList<>();
        if (!ids.isEmpty()) files.addAll(evidenceFiles.findBySourceTypeInAndSourceIdIn(List.of("assessment_instance"), ids));
        if (!responseIds.isEmpty()) files.addAll(evidenceFiles.findBySourceTypeInAndSourceIdIn(List.of("assessment_response"), responseIds));
        Map<Long, AssessmentResponse> responseById = responseRows.stream().collect(Collectors.toMap(AssessmentResponse::getResponseId, r -> r));
        List<AssessmentEvidenceDto> evidence = files.stream().filter(f -> {
            AssessmentResponse response = "assessment_response".equals(f.getSourceType()) ? responseById.get(f.getSourceId()) : null;
            return !"assessment_response".equals(f.getSourceType()) || response == null || reportableInstanceIds.contains(response.getInstanceId());
        }).map(f -> {
            AssessmentResponse response = "assessment_response".equals(f.getSourceType()) ? responseById.get(f.getSourceId()) : null;
            AssessmentInstance inst = "assessment_instance".equals(f.getSourceType()) ? instanceById.get(f.getSourceId())
                : response == null ? null : instanceById.get(response.getInstanceId());
            AssessmentQuestion q = response == null ? null : questionById.get(response.getQuestionId());
            return AssessmentEvidenceDto.builder().fileId(f.getFileId()).instanceId(inst == null ? null : inst.getInstanceId())
                .instanceReference(inst == null ? null : inst.getReference()).responseId(response == null ? null : response.getResponseId())
                .sourceType(f.getSourceType())
                .questionText(q == null ? null : q.getText()).originalName(f.getOriginalName()).description(f.getDescription())
                .mimeType(f.getMimeType()).fileSize(f.getFileSize()).uploadedByUserId(f.getUploadedByUserId()).createdAt(f.getCreatedAt()).build();
        }).toList();
        Map<String, Long> statusCounts = rows.stream().collect(Collectors.groupingBy(i -> safe(i.getComplianceStatus()), Collectors.counting()));
        Map<String, Long> departmentCounts = rows.stream().collect(Collectors.groupingBy(i -> safe(i.getDepartmentName()), Collectors.counting()));
        Map<String, Long> frameworkCounts = campaignById.values().stream()
            .collect(Collectors.groupingBy(c -> safe(c.getFramework()), Collectors.counting()));
        Set<Long> evidenceResponseIds = responseRows.isEmpty() ? Set.of() : evidenceFiles
            .findBySourceTypeInAndSourceIdIn(List.of("assessment_response"), responseRows.stream().map(AssessmentResponse::getResponseId).toList())
            .stream().map(EvidenceFile::getSourceId).collect(Collectors.toSet());
        long missingEvidence = responseRows.stream().filter(r -> reportableInstanceIds.contains(r.getInstanceId())).filter(r -> {
            AssessmentQuestion q = questionById.get(r.getQuestionId());
            return q != null && Boolean.TRUE.equals(q.getEvidenceRequired()) && !Boolean.TRUE.equals(r.getNotApplicable())
                && !evidenceResponseIds.contains(r.getResponseId());
        }).count();
        long overdue = rows.stream().filter(i -> List.of("PENDING", "IN_PROGRESS", "NEEDS_ATTESTATION", "SUBMITTED", "RESUBMITTED", "UNDER_REVIEW", "PENDING_FINAL_APPROVAL").contains(i.getStatus()))
            .filter(i -> campaignById.get(i.getCampaignId()) != null && campaignById.get(i.getCampaignId()).getResponseDeadline() != null
                && campaignById.get(i.getCampaignId()).getResponseDeadline().isBefore(LocalDate.now())).count();
        return AssessmentReportDto.builder().campaignId(campaignId).campaignName(campaign == null ? null : campaign.getName())
            .totalInstances(rows.size()).completedInstances(rows.stream().filter(i -> List.of("FINALISED", "CLOSED").contains(i.getStatus())).count())
            .overdueInstances(overdue).awaitingReview(rows.stream().filter(i -> "SUBMITTED".equals(i.getStatus())).count())
            .awaitingFinalApproval(rows.stream().filter(i -> "PENDING_FINAL_APPROVAL".equals(i.getStatus())).count())
            .complianceGaps(gaps.size()).failedOrPartialQuestions(gaps.size()).missingEvidence(missingEvidence)
            .outstandingRemediation(gaps.stream().filter(g -> Boolean.TRUE.equals(g.getConvertedToFinding())).count())
            .byComplianceStatus(statusCounts).byDepartment(departmentCounts).byFramework(frameworkCounts)
            .instances(dtos).gaps(gaps).evidence(evidence).build();
    }

    private boolean isGap(AssessmentResponse r) {
        String value = r.getResponseValue();
        if (Boolean.TRUE.equals(r.getNotApplicable())) return false;
        Integer score = AssessmentScoringService.scoreOfValue(r.getResponseTypeSnapshot(), value);
        return score != null && score < 60;
    }

    private AssessmentGapDto gapDto(AssessmentInstance inst, AssessmentResponse response, AssessmentQuestion question,
                                    Long findingId, String findingStatus) {
        return AssessmentGapDto.builder().responseId(response.getResponseId()).instanceId(inst == null ? response.getInstanceId() : inst.getInstanceId())
            .instanceReference(inst == null ? null : inst.getReference()).campaignId(inst == null ? null : inst.getCampaignId())
            .campaignName(inst == null ? null : campaigns.findById(inst.getCampaignId()).map(AssessmentCampaign::getName).orElse(null))
            .questionId(response.getQuestionId()).questionText(response.getQuestionTextSnapshot() == null && question != null ? question.getText() : response.getQuestionTextSnapshot())
            .responseValue(response.getResponseValue()).obligationId(response.getLinkedObligationIdSnapshot() == null && question != null ? question.getLinkedObligationId() : response.getLinkedObligationIdSnapshot())
            .controlId(response.getLinkedControlIdSnapshot() == null && question != null ? question.getLinkedControlId() : response.getLinkedControlIdSnapshot()).convertedToFinding(Boolean.TRUE.equals(response.getGapConverted()))
            .findingId(findingId).findingStatus(findingStatus).build();
    }

    private static String normalizedDecision(String decision) {
        return decision == null ? "" : decision.trim().toUpperCase().replace(' ', '_');
    }

    private void notifyReviewers(AssessmentInstance inst) {
        notifications.notifyRole(AppRole.CCO, NotificationConstants.CATEGORY_ASSESSMENTS,
            NotificationConstants.SEVERITY_MEDIUM,
            "Assessment submitted: " + safe(inst.getReference()), "/assessments?tab=reviews");
    }

    private List<String> mandatoryUnanswered(List<AssessmentResponse> rows, AssessmentInstance instance) {
        if (rows.isEmpty()) return List.of();
        boolean allowNotApplicable = !Boolean.FALSE.equals(setting(instance.getSettingsSnapshot(), "notApplicableAllowed"));
        Map<Long, AssessmentQuestion> byId = new HashMap<>();
        for (AssessmentQuestion q : questions.findByQuestionIdIn(rows.stream().map(AssessmentResponse::getQuestionId).toList())) {
            byId.put(q.getQuestionId(), q);
        }
        List<String> missing = new ArrayList<>();
        for (AssessmentResponse r : rows) {
            AssessmentQuestion q = byId.get(r.getQuestionId());
            boolean mandatory = r.getMandatorySnapshot() != null ? r.getMandatorySnapshot()
                : q == null || q.getIsMandatory() == null || q.getIsMandatory();
            if (!mandatory) continue;
            if (Boolean.TRUE.equals(r.getNotApplicable()) && allowNotApplicable) {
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
        if (!EDITABLE.contains(inst.getStatus()) && !"RETURNED_FOR_REWORK".equals(inst.getStatus())
                && !"CLARIFICATION_REQUESTED".equals(inst.getStatus())) {
            throw ApiException.conflict("not_editable",
                "This assessment has been submitted and is read-only unless returned for rework");
        }
    }

    private Map<String, Object> scoringConfig(AssessmentInstance inst) {
        return inst.getScoringSnapshot() == null ? Map.of() : inst.getScoringSnapshot();
    }

    private void requireReadable(AssessmentInstance instance, User user) {
        if (user == null) throw ApiException.forbidden("Assessment access is required");
        AssessmentCampaign campaign = campaigns.findById(instance.getCampaignId()).orElse(null);
        boolean assigned = user.getUserId().equals(instance.getRespondentUserId())
            || (instance.getAttestorUserId() != null && user.getUserId().equals(instance.getAttestorUserId()));
        if (campaign != null && user.getUserId().equals(campaign.getCreatedByUserId())) assigned = true;
        if (!assigned && !screenAccess.canView(user, com.atheris.compliance.tenant.backend.shared.rbac.Screen.ASSESSMENTS)) {
            throw ApiException.forbidden("Assessment access is required");
        }
        scopeService.requireInScope(user.getUserId(), instance.getDepartmentId(), instance.getTeamId());
    }

    private void requireRespondent(AssessmentInstance instance, User user) {
        requireReadable(instance, user);
        if (user == null || instance.getRespondentUserId() == null || !user.getUserId().equals(instance.getRespondentUserId())) {
            throw ApiException.forbidden("Only the assigned respondent can update this assessment");
        }
    }

    private void requireAttestor(AssessmentInstance instance, User user) {
        requireReadable(instance, user);
        if (instance.getAttestorUserId() == null || user == null || !user.getUserId().equals(instance.getAttestorUserId())) {
            throw ApiException.forbidden("Only the assigned manager or attestor can attest this assessment");
        }
    }

    private List<AssessmentResponseDto> toResponseDtos(List<AssessmentResponse> rows) {
        Map<Long, AssessmentQuestion> byId = questions.findByQuestionIdIn(rows.stream().map(AssessmentResponse::getQuestionId).distinct().toList())
            .stream().collect(Collectors.toMap(AssessmentQuestion::getQuestionId, q -> q));
        return rows.stream().map(r -> {
            AssessmentQuestion question = byId.get(r.getQuestionId());
            return AssessmentResponseDto.builder().questionId(r.getQuestionId())
                .obligationId(question == null ? null : question.getLinkedObligationId())
                .controlId(question == null ? null : question.getLinkedControlId())
                .responseType(r.getResponseTypeSnapshot() != null ? r.getResponseTypeSnapshot() : question == null ? "YES_NO" : question.getResponseType())
                .isMandatory(question == null ? true : question.getIsMandatory())
                .responseValue(r.getResponseValue()).notApplicable(r.getNotApplicable()).build();
        }).toList();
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
        Map<Long, List<AssessmentResponseHistory>> historyByResponse = rows.isEmpty() ? Map.of()
            : responseHistory.findByResponseIdInOrderByChangedAtDesc(rows.stream().map(AssessmentResponse::getResponseId).toList())
                .stream().collect(Collectors.groupingBy(AssessmentResponseHistory::getResponseId));
        List<AssessmentResponseDto> dtos = new ArrayList<>();
        for (AssessmentResponse r : rows) {
            AssessmentQuestion q = byId.get(r.getQuestionId());
            dtos.add(AssessmentResponseDto.builder()
                .responseId(r.getResponseId())
                .questionId(r.getQuestionId())
                .code(r.getQuestionCodeSnapshot() == null && q != null ? q.getCode() : r.getQuestionCodeSnapshot())
                .obligationId(r.getLinkedObligationIdSnapshot() == null && q != null ? q.getLinkedObligationId() : r.getLinkedObligationIdSnapshot())
                .controlId(r.getLinkedControlIdSnapshot() == null && q != null ? q.getLinkedControlId() : r.getLinkedControlIdSnapshot())
                .questionText(r.getQuestionTextSnapshot() == null && q != null ? q.getText() : r.getQuestionTextSnapshot())
                .responseType(r.getResponseTypeSnapshot() == null && q != null ? q.getResponseType() : r.getResponseTypeSnapshot() == null ? "YES_NO" : r.getResponseTypeSnapshot())
                .options(r.getOptionsSnapshot() == null && q != null ? q.getOptions() : r.getOptionsSnapshot())
                .section(r.getSection())
                .ordinal(r.getOrdinal())
                .isMandatory(r.getMandatorySnapshot() != null ? r.getMandatorySnapshot() : q == null || q.getIsMandatory() == null || q.getIsMandatory())
                .evidenceRequired(r.getEvidenceRequiredSnapshot() != null ? r.getEvidenceRequiredSnapshot() : q != null && Boolean.TRUE.equals(q.getEvidenceRequired()))
                .responseValue(r.getResponseValue())
                .comment(r.getComment())
                .notApplicable(r.getNotApplicable())
                .naJustification(r.getNaJustification())
                .validationStatus(r.getValidationStatus())
                .reviewerComment(r.getReviewerComment())
                .gapConverted(r.getGapConverted())
                .respondedAt(r.getRespondedAt())
                .history(historyByResponse.getOrDefault(r.getResponseId(), List.of()).stream().map(h ->
                    AssessmentResponseDto.ResponseHistoryItem.builder().responseValue(h.getResponseValue()).comment(h.getComment())
                        .reviewerComment(h.getReviewerComment()).validationStatus(h.getValidationStatus())
                        .changedByName(h.getChangedByName()).changedAt(h.getChangedAt()).build()).toList())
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
            .attestorUserId(inst.getAttestorUserId())
            .settingsSnapshot(inst.getSettingsSnapshot())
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
            .reviewedByName(inst.getReviewedByName())
            .reviewDecision(inst.getReviewDecision())
            .reviewNotes(inst.getReviewNotes())
            .closedAt(inst.getClosedAt())
            .createdAt(inst.getCreatedAt())
            .updatedAt(inst.getUpdatedAt());
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static Object setting(Map<String, Object> settings, String key) {
        return settings == null ? null : settings.get(key);
    }
}
