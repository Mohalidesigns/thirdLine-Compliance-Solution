package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AdoptionRequestDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AdoptionRequestRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentAdoptionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentApproval;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentAdoptionRequestRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentApprovalRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import com.atheris.compliance.tenant.backend.shared.util.NotificationConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AssessmentAdoptionService {

    private final AssessmentAdoptionRequestRepository repo;
    private final AssessmentTemplateRepository templates;
    private final AssessmentTemplateQuestionRepository templateQuestions;
    private final AssessmentApprovalRepository approvals;
    private final AssessmentTemplateService templateService;
    private final NotificationService notifications;
    private final UserRepository users;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<AdoptionRequestDto> list(String status) {
        List<AssessmentAdoptionRequest> rows = status == null || status.isBlank()
            ? repo.findAll()
            : repo.findByStatusOrderByCreatedAtDesc(status);
        return rows.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<AdoptionRequestDto> queue() {
        return repo.findByStatusInOrderByCreatedAtDesc(List.of("PENDING_CCO_APPROVAL", "CHANGES_REQUESTED")).stream()
            .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public AdoptionRequestDto get(Long id) {
        return toDto(repo.findById(id).orElseThrow(() -> ApiException.notFound("Adoption request not found: " + id)));
    }

    @Transactional
    public AdoptionRequestDto submit(AdoptionRequestRequest req, User u) {
        if (req.getTemplateId() == null) throw ApiException.badRequest("template_required", "Select a template to adopt");
        AssessmentTemplate t = templates.findById(req.getTemplateId())
            .orElseThrow(() -> ApiException.notFound("Template not found: " + req.getTemplateId()));
        if (Boolean.TRUE.equals(t.getAdopted()) && !pendingApproval(t)) {
            throw ApiException.conflict("template_already_active", "This template is already active. Edit it to submit a material change for re-approval.");
        }
        boolean alreadyPending = repo.findByTemplateIdAndStatusOrderByCreatedAtDesc(t.getTemplateId(), "PENDING_CCO_APPROVAL")
            .stream().anyMatch(a -> u != null && u.getUserId().equals(a.getRequestedByUserId()));
        AssessmentAdoptionRequest prior = repo.findByTemplateIdOrderByCreatedAtDesc(t.getTemplateId()).stream()
            .filter(a -> a.getRequestedByUserId() != null && u != null && a.getRequestedByUserId().equals(u.getUserId()))
            .filter(a -> "CHANGES_REQUESTED".equals(a.getStatus()) || "REJECTED".equals(a.getStatus()))
            .findFirst().orElse(null);
        if (prior != null) {
            prior.setTemplateVersion(t.getVersion());
            prior.setSubmittedAdoptedTemplateId(t.getTemplateId());
            prior.setSubmittedQuestions(req.getQuestions());
            prior.setSubmittedScoring(req.getScoring());
            prior.setPurpose(req.getPurpose());
            prior.setConfiguration(req.getConfiguration());
            prior.setRequestedByName(u == null ? prior.getRequestedByName() : u.getFullName());
            prior.setStatus("PENDING_CCO_APPROVAL");
            prior.setDecision(null);
            prior.setDecisionNotes(null);
            prior.setDecidedByUserId(null);
            prior.setDecidedByName(null);
            prior.setDecidedAt(null);
            prior.setCycle(prior.getCycle() + 1);
            AssessmentAdoptionRequest resubmitted = repo.save(prior);
            recordApproval("TEMPLATE_ADOPTION", resubmitted.getRequestId(), "CCO_ADOPTION", resubmitted.getTemplateVersion(),
                "RESUBMITTED", req.getPurpose(), "CHANGES_REQUESTED", "PENDING_CCO_APPROVAL", u);
            audit.logCurrentUser("assessment_adoption_resubmitted", "assessment_adoption", resubmitted.getRequestId(),
                Map.of("cycle", resubmitted.getCycle(), "templateVersion", resubmitted.getTemplateVersion()));
            notifyCco(resubmitted, t);
            return toDto(resubmitted);
        }
        if (alreadyPending) {
            throw ApiException.conflict("approval_already_pending", "An adoption request for this template is already awaiting CCO approval");
        }
        AssessmentAdoptionRequest saved = repo.save(AssessmentAdoptionRequest.builder()
            .templateId(t.getTemplateId())
            .templateVersion(t.getVersion())
            .submittedAdoptedTemplateId(t.getTemplateId())
            .submittedQuestions(req.getQuestions())
            .submittedScoring(req.getScoring())
            .purpose(req.getPurpose())
            .configuration(req.getConfiguration())
            .requestedByUserId(u == null ? null : u.getUserId())
            .requestedByName(u == null ? null : u.getFullName())
            .status("PENDING_CCO_APPROVAL")
            .cycle(nextCycle(t.getTemplateId()))
            .build());
        audit.logCurrentUser("assessment_adoption_submitted", "assessment_adoption", saved.getRequestId(),
            Map.of("templateId", t.getTemplateId(), "templateName", t.getName() == null ? "" : t.getName()));
        notifyCco(saved, t);
        return toDto(saved);
    }

    @Transactional
    public void upsertPendingApproval(Long templateId, Map<String, Object> scoring) {
        AssessmentTemplate t = templates.findById(templateId)
            .orElseThrow(() -> ApiException.notFound("Template not found: " + templateId));
        AssessmentAdoptionRequest existing = repo.findByTemplateIdOrderByCreatedAtDesc(templateId)
            .stream().findFirst().orElse(null);
        List<com.atheris.compliance.tenant.backend.modules.assessments.dto.TemplateQuestionRequest> currentQuestions =
            templateQuestions.findByTemplateIdOrderByOrdinalAsc(templateId).stream()
                .map(q -> com.atheris.compliance.tenant.backend.modules.assessments.dto.TemplateQuestionRequest.builder()
                    .questionId(q.getQuestionId()).section(q.getSection()).ordinal(q.getOrdinal())
                    .weightOverride(q.getWeightOverride()).mandatoryOverride(q.getMandatoryOverride())
                    .evidenceOverride(q.getEvidenceOverride()).build())
                .toList();
        if (existing != null) {
            existing.setTemplateVersion(t.getVersion());
            existing.setSubmittedAdoptedTemplateId(templateId);
            existing.setSubmittedQuestions(currentQuestions);
            existing.setSubmittedScoring(scoring);
            if (!"PENDING_CCO_APPROVAL".equals(existing.getStatus())) {
                existing.setStatus("PENDING_CCO_APPROVAL");
                existing.setDecision(null);
                existing.setDecisionNotes(null);
                existing.setDecidedByUserId(null);
                existing.setDecidedByName(null);
                existing.setDecidedAt(null);
                existing.setCycle((existing.getCycle() == null ? 1 : existing.getCycle()) + 1);
            }
            repo.save(existing);
            audit.logCurrentUser("assessment_adoption_refreshed", "assessment_adoption", existing.getRequestId(),
                Map.of("templateVersion", t.getVersion()));
            return;
        }
        AssessmentAdoptionRequest saved = repo.save(AssessmentAdoptionRequest.builder()
            .templateId(templateId)
            .templateVersion(t.getVersion())
            .submittedAdoptedTemplateId(templateId)
            .submittedQuestions(currentQuestions)
            .submittedScoring(scoring)
            .purpose("Material change to an adopted template")
            .status("PENDING_CCO_APPROVAL")
            .cycle(nextCycle(templateId))
            .build());
        audit.logCurrentUser("assessment_adoption_submitted", "assessment_adoption", saved.getRequestId(),
            Map.of("templateId", templateId, "templateVersion", t.getVersion()));
        notifyCco(saved, t);
    }

    private boolean pendingApproval(AssessmentTemplate t) {
        return t.getApprovedVersion() == null || !t.getApprovedVersion().equals(t.getVersion());
    }

    @Transactional
    public AdoptionRequestDto decide(Long id, String decision, String notes, User u) {
        if (decision == null) throw ApiException.badRequest("decision_required", "A decision is required");
        String d = decision.trim().toUpperCase();
        if (!d.equals("APPROVED") && !d.equals("CHANGES_REQUESTED") && !d.equals("REJECTED")) {
            throw ApiException.badRequest("invalid_decision", "Decision must be APPROVED, CHANGES_REQUESTED or REJECTED");
        }
        AssessmentAdoptionRequest r = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Adoption request not found: " + id));
        if (!"PENDING_CCO_APPROVAL".equals(r.getStatus())) {
            throw ApiException.conflict("already_decided", "This adoption request has already been decided");
        }
        String previous = r.getStatus();
        r.setStatus(d);
        r.setDecision(d);
        r.setDecisionNotes(notes);
        r.setDecidedByUserId(u == null ? null : u.getUserId());
        r.setDecidedByName(u == null ? null : u.getFullName());
        r.setDecidedAt(Instant.now());
        repo.save(r);
        recordApproval("TEMPLATE_ADOPTION", r.getRequestId(), "CCO_ADOPTION", r.getTemplateVersion(), d, notes,
            previous, d, u);
        if ("APPROVED".equals(d)) {
            activate(r, u);
            audit.logCurrentUser("assessment_adoption_approved", "assessment_adoption", id, Map.of("decision", d, "activated", true));
        } else {
            audit.logCurrentUser("assessment_adoption_" + d.toLowerCase(), "assessment_adoption", id, Map.of("decision", d));
        }
        return toDto(r);
    }

    @Transactional
    public AdoptionRequestDto complete(Long id, User u) {
        AssessmentAdoptionRequest r = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Adoption request not found: " + id));
        if (!"APPROVED".equals(r.getStatus())) {
            throw ApiException.conflict("not_approved", "Only an approved adoption request can be completed");
        }
        activate(r, u);
        return toDto(r);
    }

    private void activate(AssessmentAdoptionRequest r, User u) {
        if (r.getAdoptedTemplateId() != null) {
            return;
        }
        AssessmentTemplate t = templates.findById(r.getTemplateId())
            .orElseThrow(() -> ApiException.notFound("Template not found: " + r.getTemplateId()));
        if (r.getSubmittedQuestions() != null) {
            templateService.applyQuestionSelection(t.getTemplateId(), r.getSubmittedQuestions());
        }
        if (r.getSubmittedScoring() != null) t.setScoring(r.getSubmittedScoring());
        t.setAdopted(true);
        t.setApprovedVersion(t.getVersion() == null ? 1 : t.getVersion());
        templates.save(t);
        r.setSubmittedAdoptedTemplateId(t.getTemplateId());
        r.setAdoptedTemplateId(t.getTemplateId());
        repo.save(r);
        recordApproval("TEMPLATE_ADOPTION", r.getRequestId(), "ADOPTION_COMPLETED", t.getVersion(), "ADOPTED",
            null, "APPROVED", "ADOPTED", u);
        audit.logCurrentUser("assessment_adoption_completed", "assessment_adoption", r.getRequestId(),
            Map.of("adoptedTemplateId", t.getTemplateId(), "version", t.getVersion()));
    }

    private void notifyCco(AssessmentAdoptionRequest r, AssessmentTemplate t) {
        String link = "/assessments/templates/" + t.getTemplateId();
        String summary = "Template adoption awaiting approval: " + (t.getName() == null ? "" : t.getName());
        long questionCount = templateQuestions.countByTemplateId(t.getTemplateId());
        String body = "A template adoption request is awaiting your approval.\n\n"
            + "Template: " + safe(t.getName()) + "\n"
            + "Category: " + safe(t.getCategory()) + "\n"
            + "Framework: " + safe(t.getFramework()) + "\n"
            + "Questions: " + questionCount + "\n"
            + "Requested by: " + safe(r.getRequestedByName()) + "\n"
            + "Purpose: " + safe(r.getPurpose()) + "\n\n"
            + "Review the full template and approve, request changes or reject in the approval queue.";
        notifications.notifyRoleEmailed(AppRole.CCO, NotificationConstants.CATEGORY_ASSESSMENTS,
            NotificationConstants.SEVERITY_MEDIUM, summary, link,
            "Assessment template awaiting approval: " + safe(t.getName()), body);
    }

    private static String safe(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    private int nextCycle(Long templateId) {
        return repo.findByTemplateIdOrderByCreatedAtDesc(templateId).size() + 1;
    }

    private void recordApproval(String subjectType, Long subjectId, String stage, Integer version,
                                String decision, String comments, String previous, String next, User u) {
        approvals.save(AssessmentApproval.builder()
            .subjectType(subjectType).subjectId(subjectId).stage(stage).versionReviewed(version)
            .decision(decision).comments(comments).previousState(previous).nextState(next)
            .decidedByUserId(u == null ? null : u.getUserId())
            .decidedByName(u == null ? null : u.getFullName())
            .decidedAt(Instant.now())
            .build());
    }

    private AdoptionRequestDto toDto(AssessmentAdoptionRequest r) {
        AssessmentTemplate t = templates.findById(r.getTemplateId()).orElse(null);
        return AdoptionRequestDto.builder()
            .requestId(r.getRequestId())
            .templateId(r.getTemplateId())
            .templateName(t == null ? null : t.getName())
            .templateCategory(t == null ? null : t.getCategory())
            .templateFramework(t == null ? null : t.getFramework())
            .templateDescription(t == null ? null : t.getDescription())
            .templateVersion(r.getTemplateVersion())
            .sourceTemplateId(r.getTemplateId())
            .adoptedTemplateId(r.getAdoptedTemplateId())
            .purpose(r.getPurpose())
            .configuration(r.getConfiguration())
            .requestedByUserId(r.getRequestedByUserId())
            .requestedByName(r.getRequestedByName())
            .status(r.getStatus())
            .decision(r.getDecision())
            .decisionNotes(r.getDecisionNotes())
            .decidedByUserId(r.getDecidedByUserId())
            .decidedByName(r.getDecidedByName())
            .decidedAt(r.getDecidedAt())
            .cycle(r.getCycle())
            .questionCount(t == null ? null : templateQuestions.countByTemplateId(t.getTemplateId()))
            .createdAt(r.getCreatedAt())
            .build();
    }
}
