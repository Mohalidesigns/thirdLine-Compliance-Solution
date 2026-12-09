package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AdoptionRequestDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AdoptionRequestRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentTemplateDto;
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
        return repo.findByStatusOrderByCreatedAtDesc("PENDING_CCO_APPROVAL").stream().map(this::toDto).toList();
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
        String cycleSource = t.getSource();
        AssessmentAdoptionRequest saved = repo.save(AssessmentAdoptionRequest.builder()
            .templateId(t.getTemplateId())
            .templateVersion(t.getVersion())
            .purpose(req.getPurpose())
            .configuration(req.getConfiguration())
            .requestedByUserId(u == null ? null : u.getUserId())
            .requestedByName(u == null ? null : u.getFullName())
            .status("PENDING_CCO_APPROVAL")
            .cycle(nextCycle(t.getTemplateId()))
            .build());
        audit.logCurrentUser("assessment_adoption_submitted", "assessment_adoption", saved.getRequestId(),
            Map.of("templateId", t.getTemplateId(), "templateName", t.getName() == null ? "" : t.getName(), "source", cycleSource == null ? "" : cycleSource));
        notifyCco(saved, t);
        return toDto(saved);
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
        audit.logCurrentUser("assessment_adoption_" + d.toLowerCase(), "assessment_adoption", id, Map.of("decision", d));
        return toDto(r);
    }

    @Transactional
    public AdoptionRequestDto complete(Long id, User u) {
        AssessmentAdoptionRequest r = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Adoption request not found: " + id));
        if (!"APPROVED".equals(r.getStatus())) {
            throw ApiException.conflict("not_approved", "Only an approved adoption request can be completed");
        }
        if (r.getAdoptedTemplateId() != null) {
            return toDto(r);
        }
        AssessmentTemplateDto adopted = templateService.copy(r.getTemplateId(), u == null ? null : u.getUserId());
        AssessmentTemplate fresh = templates.findById(adopted.getTemplateId()).orElseThrow();
        fresh.setStatus("APPROVED");
        fresh.setSource("ADOPTED");
        fresh.setVersion(r.getTemplateVersion() + 1);
        templates.save(fresh);
        r.setAdoptedTemplateId(fresh.getTemplateId());
        repo.save(r);
        audit.logCurrentUser("assessment_adoption_completed", "assessment_adoption", id,
            Map.of("adoptedTemplateId", fresh.getTemplateId()));
        return toDto(r);
    }

    private void notifyCco(AssessmentAdoptionRequest r, AssessmentTemplate t) {
        String link = "/assessments?tab=approvals";
        String summary = "Template adoption awaiting approval: " + (t.getName() == null ? "" : t.getName());
        notifications.notifyRole(AppRole.CCO, NotificationConstants.CATEGORY_ASSESSMENTS,
            NotificationConstants.SEVERITY_MEDIUM, summary, link);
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
            .templateVersion(r.getTemplateVersion())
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
