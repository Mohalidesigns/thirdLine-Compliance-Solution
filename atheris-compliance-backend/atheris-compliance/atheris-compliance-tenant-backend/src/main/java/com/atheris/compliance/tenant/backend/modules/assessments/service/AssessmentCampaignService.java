package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentCampaignDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentCampaignRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentApproval;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentCampaign;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentApprovalRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentCampaignRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentResponseRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AssessmentCampaignService {

    private final AssessmentCampaignRepository repo;
    private final AssessmentTemplateRepository templates;
    private final AssessmentTemplateQuestionRepository templateQuestions;
    private final AssessmentInstanceRepository instances;
    private final AssessmentResponseRepository responses;
    private final AssessmentApprovalRepository approvals;
    private final NotificationService notifications;
    private final UserRepository users;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Page<AssessmentCampaignDto> search(String q, String status, int page, int size) {
        Specification<AssessmentCampaign> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                ps.add(cb.like(cb.lower(root.get("name")), "%" + q.trim().toLowerCase() + "%"));
            }
            if (status != null && !status.isBlank()) ps.add(cb.equal(root.get("status"), status));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        return repo.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200),
            Sort.by(Sort.Direction.DESC, "campaignId"))).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public AssessmentCampaignDto get(Long id) {
        return toDto(repo.findById(id).orElseThrow(() -> ApiException.notFound("Campaign not found: " + id)));
    }

    @Transactional
    public AssessmentCampaignDto create(AssessmentCampaignRequest req, User u) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isBlank()) throw ApiException.badRequest("name_required", "Campaign name is required");
        if (req.getTemplateId() == null) throw ApiException.badRequest("template_required", "Select an adopted template");
        if (req.getResponseDeadline() != null && req.getPlannedStartDate() != null
                && req.getResponseDeadline().isBefore(req.getPlannedStartDate())) {
            throw ApiException.badRequest("invalid_timeline", "Response deadline cannot be before the planned start date");
        }
        AssessmentTemplate t = templates.findById(req.getTemplateId())
            .orElseThrow(() -> ApiException.notFound("Template not found: " + req.getTemplateId()));
        if (!"APPROVED".equals(t.getStatus()) || !Boolean.TRUE.equals(t.getAdopted())) {
            throw ApiException.badRequest("template_not_adopted", "Template must be approved and adopted before campaign creation");
        }
        AssessmentCampaign saved = repo.save(AssessmentCampaign.builder()
            .reference(null)
            .name(name)
            .description(req.getDescription())
            .purpose(req.getPurpose())
            .assessmentType(req.getAssessmentType())
            .framework(req.getFramework())
            .assessmentPeriod(req.getAssessmentPeriod())
            .templateId(t.getTemplateId())
            .templateVersion(t.getVersion())
            .scope(req.getScope())
            .respondents(req.getRespondents())
            .settings(req.getSettings())
            .scoring(req.getScoring())
            .plannedStartDate(req.getPlannedStartDate())
            .responseDeadline(req.getResponseDeadline())
            .reviewDeadline(req.getReviewDeadline())
            .attestationDeadline(req.getAttestationDeadline())
            .status("DRAFT")
            .createdByUserId(u == null ? null : u.getUserId())
            .build());
        if (saved.getReference() == null) {
            saved.setReference("CAM-%04d".formatted(saved.getCampaignId()));
            repo.save(saved);
        }
        audit.logCurrentUser("assessment_campaign_created", "assessment_campaign", saved.getCampaignId(),
            Map.of("name", name));
        return toDto(saved);
    }

    @Transactional
    public AssessmentCampaignDto update(Long id, AssessmentCampaignRequest req) {
        AssessmentCampaign c = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Campaign not found: " + id));
        if ("APPROVED".equals(c.getStatus()) || "LAUNCHED".equals(c.getStatus())) {
            boolean material = materialChange(c, req);
            if (material) {
                throw ApiException.conflict("approval_invalidated",
                    "Material changes after approval require resubmission to the CCO");
            }
        }
        if (req.getName() != null && !req.getName().trim().isBlank()) c.setName(req.getName().trim());
        if (req.getDescription() != null) c.setDescription(req.getDescription());
        if (req.getPurpose() != null) c.setPurpose(req.getPurpose());
        if (req.getAssessmentType() != null) c.setAssessmentType(req.getAssessmentType());
        if (req.getFramework() != null) c.setFramework(req.getFramework());
        if (req.getAssessmentPeriod() != null) c.setAssessmentPeriod(req.getAssessmentPeriod());
        if (req.getTemplateId() != null && !req.getTemplateId().equals(c.getTemplateId())) {
            AssessmentTemplate t = templates.findById(req.getTemplateId())
                .orElseThrow(() -> ApiException.notFound("Template not found: " + req.getTemplateId()));
            c.setTemplateId(t.getTemplateId());
            c.setTemplateVersion(t.getVersion());
        }
        if (req.getScope() != null) c.setScope(req.getScope());
        if (req.getRespondents() != null) c.setRespondents(req.getRespondents());
        if (req.getSettings() != null) c.setSettings(req.getSettings());
        if (req.getScoring() != null) c.setScoring(req.getScoring());
        if (req.getPlannedStartDate() != null) c.setPlannedStartDate(req.getPlannedStartDate());
        if (req.getResponseDeadline() != null) c.setResponseDeadline(req.getResponseDeadline());
        if (req.getReviewDeadline() != null) c.setReviewDeadline(req.getReviewDeadline());
        if (req.getAttestationDeadline() != null) c.setAttestationDeadline(req.getAttestationDeadline());
        AssessmentCampaign saved = repo.save(c);
        audit.logCurrentUser("assessment_campaign_updated", "assessment_campaign", id, Map.of());
        return toDto(saved);
    }

    @Transactional
    public AssessmentCampaignDto submitForApproval(Long id, User u) {
        AssessmentCampaign c = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Campaign not found: " + id));
        if (!"DRAFT".equals(c.getStatus()) && !"CHANGES_REQUESTED".equals(c.getStatus())) {
            throw ApiException.conflict("not_draft", "Only a draft campaign can be submitted for approval");
        }
        if (c.getResponseDeadline() != null && c.getPlannedStartDate() != null
                && c.getResponseDeadline().isBefore(c.getPlannedStartDate())) {
            throw ApiException.badRequest("invalid_timeline", "Response deadline cannot be before the planned start date");
        }
        c.setStatus("PENDING_CCO_APPROVAL");
        repo.save(c);
        audit.logCurrentUser("assessment_campaign_submitted", "assessment_campaign", id, Map.of());
        notifications.notifyRole(AppRole.CCO, NotificationConstants.CATEGORY_ASSESSMENTS,
            NotificationConstants.SEVERITY_MEDIUM,
            "Campaign awaiting approval: " + c.getName(), "/assessments?tab=approvals");
        return toDto(c);
    }

    @Transactional
    public AssessmentCampaignDto decide(Long id, String decision, String notes, User u) {
        if (decision == null) throw ApiException.badRequest("decision_required", "A decision is required");
        String d = decision.trim().toUpperCase();
        if (!d.equals("APPROVED") && !d.equals("CHANGES_REQUESTED") && !d.equals("REJECTED")) {
            throw ApiException.badRequest("invalid_decision", "Decision must be APPROVED, CHANGES_REQUESTED or REJECTED");
        }
        AssessmentCampaign c = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Campaign not found: " + id));
        if (!"PENDING_CCO_APPROVAL".equals(c.getStatus())) {
            throw ApiException.conflict("not_pending", "This campaign is not awaiting approval");
        }
        if ("APPROVED".equals(d) && c.getResponseDeadline() != null && c.getPlannedStartDate() != null
                && c.getResponseDeadline().isBefore(c.getPlannedStartDate())) {
            throw ApiException.badRequest("invalid_timeline", "Response deadline cannot be before the planned start date");
        }
        String previous = c.getStatus();
        c.setStatus(d);
        c.setDecision(d);
        c.setDecisionNotes(notes);
        c.setDecidedByUserId(u == null ? null : u.getUserId());
        c.setDecidedByName(u == null ? null : u.getFullName());
        c.setDecidedAt(Instant.now());
        repo.save(c);
        approvals.save(AssessmentApproval.builder()
            .subjectType("CAMPAIGN").subjectId(id).stage("CCO_SCHEDULING").versionReviewed(c.getTemplateVersion())
            .decision(d).comments(notes).previousState(previous).nextState(d)
            .decidedByUserId(u == null ? null : u.getUserId())
            .decidedByName(u == null ? null : u.getFullName())
            .decidedAt(Instant.now()).build());
        audit.logCurrentUser("assessment_campaign_" + d.toLowerCase(), "assessment_campaign", id, Map.of("decision", d));
        return toDto(c);
    }

    @Transactional
    public AssessmentCampaignDto launch(Long id, User u) {
        AssessmentCampaign c = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Campaign not found: " + id));
        if (!"APPROVED".equals(c.getStatus())) {
            throw ApiException.conflict("not_approved", "Only an approved campaign can be launched");
        }
        if (instances.countByCampaignId(c.getCampaignId()) > 0) {
            throw ApiException.conflict("campaign_already_launched", "This campaign has already generated assessment instances");
        }
        c.setStatus("LAUNCHED");
        c.setLaunchedAt(Instant.now());
        repo.save(c);
        generateInstances(c, u);
        audit.logCurrentUser("assessment_campaign_launched", "assessment_campaign", id,
            Map.of("name", c.getName() == null ? "" : c.getName()));
        return toDto(c);
    }

    private void generateInstances(AssessmentCampaign c, User u) {
        if (instances.countByCampaignId(c.getCampaignId()) > 0) {
            throw ApiException.conflict("campaign_instances_exist", "This assessment has already generated respondent self-assessments");
        }
        List<AssessmentTemplateQuestion> questions = templateQuestions.findByTemplateIdOrderByOrdinalAsc(c.getTemplateId());
        if (questions.isEmpty()) throw ApiException.badRequest("template_questions_required", "The adopted template has no questions to launch");
        List<Integer> respondentIds = respondentIds(c.getRespondents());
        if (respondentIds.isEmpty()) {
            AssessmentInstance inst = instances.save(AssessmentInstance.builder()
                .campaignId(c.getCampaignId()).templateId(c.getTemplateId()).templateVersion(c.getTemplateVersion())
                .reference(instanceRef(c, 1)).status("PENDING").build());
            seedResponses(inst.getInstanceId(), questions);
            return;
        }
        if (respondentIds.stream().distinct().count() != respondentIds.size()) {
            throw ApiException.badRequest("duplicate_respondents", "A respondent can only be assigned once per campaign");
        }
        int seq = 1;
        for (Integer rid : respondentIds) {
            User respondent = users.findById(rid).orElse(null);
            AssessmentInstance inst = instances.save(AssessmentInstance.builder()
                .campaignId(c.getCampaignId()).templateId(c.getTemplateId()).templateVersion(c.getTemplateVersion())
                .reference(instanceRef(c, seq++))
                .respondentUserId(rid)
                .respondentName(respondent == null ? null : respondent.getFullName())
                .status("PENDING")
                .build());
            seedResponses(inst.getInstanceId(), questions);
            if (respondent != null) {
                notifications.notifyUser(rid, NotificationConstants.CATEGORY_ASSESSMENTS,
                    NotificationConstants.SEVERITY_MEDIUM,
                    "Assessment assigned: " + c.getName(), "/assessments?tab=assessments");
            }
        }
    }

    private void seedResponses(Long instanceId, List<AssessmentTemplateQuestion> questions) {
        List<AssessmentResponse> rows = new ArrayList<>();
        for (AssessmentTemplateQuestion q : questions) {
            rows.add(AssessmentResponse.builder()
                .instanceId(instanceId).questionId(q.getQuestionId())
                .section(q.getSection()).ordinal(q.getOrdinal()).build());
        }
        if (!rows.isEmpty()) responses.saveAll(rows);
    }

    @SuppressWarnings("unchecked")
    private List<Integer> respondentIds(Map<String, Object> respondents) {
        if (respondents == null) return List.of();
        Object ids = respondents.get("userIds");
        if (!(ids instanceof List<?> list)) return List.of();
        List<Integer> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Number n) out.add(n.intValue());
            else if (o != null) {
                try { out.add(Integer.parseInt(o.toString())); } catch (NumberFormatException ignored) {}
            }
        }
        return out;
    }

    private String instanceRef(AssessmentCampaign c, int seq) {
        return "AI-%d-%03d".formatted(c.getCampaignId(), seq);
    }

    private boolean materialChange(AssessmentCampaign c, AssessmentCampaignRequest req) {
        if (req.getTemplateId() != null && !req.getTemplateId().equals(c.getTemplateId())) return true;
        if (req.getAssessmentPeriod() != null && !req.getAssessmentPeriod().equals(c.getAssessmentPeriod())) return true;
        if (req.getScope() != null && !req.getScope().equals(c.getScope())) return true;
        if (req.getScoring() != null && !req.getScoring().equals(c.getScoring())) return true;
        if (req.getSettings() != null && !req.getSettings().equals(c.getSettings())) return true;
        return false;
    }

    private AssessmentCampaignDto toDto(AssessmentCampaign c) {
        AssessmentTemplate t = templates.findById(c.getTemplateId()).orElse(null);
        return AssessmentCampaignDto.builder()
            .campaignId(c.getCampaignId()).reference(c.getReference()).name(c.getName())
            .description(c.getDescription()).purpose(c.getPurpose()).assessmentType(c.getAssessmentType())
            .framework(c.getFramework()).assessmentPeriod(c.getAssessmentPeriod())
            .templateId(c.getTemplateId()).templateName(t == null ? null : t.getName()).templateVersion(c.getTemplateVersion())
            .scope(c.getScope()).respondents(c.getRespondents()).settings(c.getSettings()).scoring(c.getScoring())
            .plannedStartDate(c.getPlannedStartDate()).responseDeadline(c.getResponseDeadline())
            .reviewDeadline(c.getReviewDeadline()).attestationDeadline(c.getAttestationDeadline())
            .status(c.getStatus()).decision(c.getDecision()).decisionNotes(c.getDecisionNotes())
            .decidedByUserId(c.getDecidedByUserId()).decidedByName(c.getDecidedByName()).decidedAt(c.getDecidedAt())
            .launchedAt(c.getLaunchedAt()).createdByUserId(c.getCreatedByUserId())
            .instanceCount(instances.countByCampaignId(c.getCampaignId()))
            .createdAt(c.getCreatedAt()).updatedAt(c.getUpdatedAt())
            .build();
    }
}
