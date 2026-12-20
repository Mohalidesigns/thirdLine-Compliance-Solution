package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentTemplateDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentTemplateRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.TemplateQuestionDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.TemplateQuestionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateObligation;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentAdoptionRequestRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateObligationRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.atheris.compliance.tenant.backend.modules.obligations.entity.Obligation;
import com.atheris.compliance.tenant.backend.modules.obligations.repository.ObligationRepository;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AssessmentTemplateService {

    private final AssessmentTemplateRepository repo;
    private final AssessmentTemplateQuestionRepository templateQuestions;
    private final AssessmentQuestionRepository questions;
    private final AssessmentInstanceRepository instances;
    private final AssessmentAdoptionRequestRepository adoptionRequests;
    private final AssessmentTemplateObligationRepository templateObligations;
    private final ObligationRepository obligations;
    private final AssessmentQuestionThemeService themes;
    private final AssessmentAdoptionService adoptionService;
    private final AuditService audit;

    public AssessmentTemplateService(AssessmentTemplateRepository repo,
                                     AssessmentTemplateQuestionRepository templateQuestions,
                                     AssessmentQuestionRepository questions,
                                     AssessmentInstanceRepository instances,
                                     AssessmentAdoptionRequestRepository adoptionRequests,
                                     AssessmentTemplateObligationRepository templateObligations,
                                     ObligationRepository obligations,
                                     AssessmentQuestionThemeService themes,
                                     @Lazy AssessmentAdoptionService adoptionService,
                                     AuditService audit) {
        this.repo = repo;
        this.templateQuestions = templateQuestions;
        this.questions = questions;
        this.instances = instances;
        this.adoptionRequests = adoptionRequests;
        this.templateObligations = templateObligations;
        this.obligations = obligations;
        this.themes = themes;
        this.adoptionService = adoptionService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<AssessmentTemplateDto> search(String q, String category, String status, int page, int size) {
        Specification<AssessmentTemplate> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.like(cb.lower(root.get("name")), like));
            }
            if (category != null && !category.isBlank()) ps.add(cb.equal(root.get("category"), category));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<AssessmentTemplate> rows = repo.findAll(spec,
            PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "templateId")));
        Set<Long> pending = openPendingTemplateIds();
        return rows.map(t -> toSummary(t, pending.contains(t.getTemplateId())));
    }

    @Transactional(readOnly = true)
    public Page<AssessmentTemplateDto> searchAdopted(String q, String category, int page, int size) {
        Specification<AssessmentTemplate> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.isTrue(root.get("adopted")));
            if (q != null && !q.isBlank()) ps.add(cb.like(cb.lower(root.get("name")), "%" + q.trim().toLowerCase() + "%"));
            if (category != null && !category.isBlank()) ps.add(cb.equal(root.get("category"), category));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Set<Long> pending = openPendingTemplateIds();
        return repo.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200),
            Sort.by(Sort.Direction.ASC, "name"))).map(t -> toSummary(t, pending.contains(t.getTemplateId())));
    }

    @Transactional(readOnly = true)
    public Page<AssessmentTemplateDto> searchAvailable(String q, String category, String status, int page, int size) {
        Specification<AssessmentTemplate> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.or(cb.isFalse(root.get("adopted")), cb.isNull(root.get("adopted"))));
            if (q != null && !q.isBlank()) ps.add(cb.like(cb.lower(root.get("name")), "%" + q.trim().toLowerCase() + "%"));
            if (category != null && !category.isBlank()) ps.add(cb.equal(root.get("category"), category));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Set<Long> pending = openPendingTemplateIds();
        return repo.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200),
            Sort.by(Sort.Direction.DESC, "templateId"))).map(t -> toSummary(t, pending.contains(t.getTemplateId())));
    }

    @Transactional(readOnly = true)
    public AssessmentTemplateDto get(Long id) {
        AssessmentTemplate t = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Template not found: " + id));
        return toDetail(t, hasOpenPending(id));
    }

    @Transactional
    public AssessmentTemplateDto create(AssessmentTemplateRequest req, Integer userId) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isBlank()) throw ApiException.badRequest("name_required", "Template name is required");
        AssessmentTemplate t = AssessmentTemplate.builder()
            .code(trim(req.getCode()))
            .name(name)
            .category(req.getCategory())
            .framework(req.getFramework())
            .appliesTo(req.getAppliesTo())
            .versionNote(req.getVersionNote())
            .description(req.getDescription())
            .ownerUserId(req.getOwnerUserId())
            .ownerName(req.getOwnerName())
            .scoring(req.getScoring() == null ? defaultScoring() : req.getScoring())
            .createdByUserId(userId)
            .build();
        AssessmentTemplate saved = repo.save(t);
        replaceQuestions(saved.getTemplateId(), req.getQuestions());
        replaceObligations(saved.getTemplateId(), req.getObligationIds());
        audit.logCurrentUser("assessment_template_created", "assessment_template", saved.getTemplateId(),
            Map.of("name", name));
        return toDetail(saved, false);
    }

    @Transactional
    public AssessmentTemplateDto update(Long id, AssessmentTemplateRequest req) {
        AssessmentTemplate t = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Template not found: " + id));
        if (req.getName() != null && !req.getName().trim().isBlank()) t.setName(req.getName().trim());
        if (req.getCode() != null) t.setCode(trim(req.getCode()));
        if (req.getCategory() != null) t.setCategory(req.getCategory());
        if (req.getFramework() != null) t.setFramework(req.getFramework());
        if (req.getAppliesTo() != null) t.setAppliesTo(req.getAppliesTo());
        if (req.getVersionNote() != null) t.setVersionNote(req.getVersionNote());
        if (req.getDescription() != null) t.setDescription(req.getDescription());
        if (req.getOwnerUserId() != null) t.setOwnerUserId(req.getOwnerUserId());
        if (req.getOwnerName() != null) t.setOwnerName(req.getOwnerName());
        if (req.getScoring() != null) t.setScoring(req.getScoring());
        if (req.getQuestions() != null) replaceQuestions(id, req.getQuestions());
        if (req.getObligationIds() != null) replaceObligations(id, req.getObligationIds());
        boolean adopted = Boolean.TRUE.equals(t.getAdopted());
        if (adopted && instances.countByTemplateIdAndStatusNot(id, "REJECTED") > 0) {
            t.setVersion((t.getVersion() == null ? 1 : t.getVersion()) + 1);
        }
        AssessmentTemplate saved = repo.save(t);
        if (adopted) {
            adoptionService.upsertPendingApproval(id, req.getScoring());
        }
        audit.logCurrentUser("assessment_template_updated", "assessment_template", id,
            Map.of("name", saved.getName() == null ? "" : saved.getName(), "adopted", adopted));
        return toDetail(saved, hasOpenPending(id));
    }

    @Transactional
    public void delete(Long id) {
        AssessmentTemplate t = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Template not found: " + id));
        if (Boolean.TRUE.equals(t.getAdopted())) {
            throw ApiException.conflict("template_active", "An active adopted template cannot be deleted.");
        }
        templateQuestions.deleteByTemplateId(id);
        repo.delete(t);
        audit.logCurrentUser("assessment_template_deleted", "assessment_template", id, Map.of());
    }

    @Transactional(readOnly = true)
    public List<TemplateQuestionDto> questionnaire(Long templateId) {
        AssessmentTemplate t = repo.findById(templateId)
            .orElseThrow(() -> ApiException.notFound("Template not found: " + templateId));
        return questionsOf(t);
    }

    @Transactional(readOnly = true)
    public List<String> categories() {
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (AssessmentTemplate t : repo.findAllByOrderByUpdatedAtDesc()) {
            if (t.getCategory() != null && !t.getCategory().isBlank()) seen.put(t.getCategory(), true);
        }
        return new ArrayList<>(seen.keySet());
    }

    @Transactional
    public void applyQuestionSelection(Long templateId, List<TemplateQuestionRequest> reqs) {
        replaceQuestions(templateId, reqs);
    }

    private void replaceQuestions(Long templateId, List<TemplateQuestionRequest> reqs) {
        templateQuestions.deleteByTemplateId(templateId);
        if (reqs == null || reqs.isEmpty()) return;
        Set<Long> ids = new HashSet<>();
        List<AssessmentTemplateQuestion> rows = new ArrayList<>();
        int ordinal = 0;
        for (TemplateQuestionRequest r : reqs) {
            if (r.getQuestionId() == null || !ids.add(r.getQuestionId())) continue;
            rows.add(AssessmentTemplateQuestion.builder()
                .templateId(templateId)
                .questionId(r.getQuestionId())
                .section(r.getSection())
                .ordinal(r.getOrdinal() == null ? ordinal : r.getOrdinal())
                .weightOverride(r.getWeightOverride())
                .mandatoryOverride(r.getMandatoryOverride())
                .evidenceOverride(r.getEvidenceOverride())
                .build());
            ordinal++;
        }
        templateQuestions.saveAll(rows);
    }

    private AssessmentTemplateDto toSummary(AssessmentTemplate t, boolean pending) {
        return base(t, pending).questionCount(templateQuestions.countByTemplateId(t.getTemplateId())).build();
    }

    private AssessmentTemplateDto toDetail(AssessmentTemplate t, boolean pending) {
        return base(t, pending).questionCount((long) questionsOf(t).size()).questions(questionsOf(t))
            .obligations(obligationRefs(t.getTemplateId())).build();
    }

    private void replaceObligations(Long templateId, List<Long> obligationIds) {
        templateObligations.deleteByTemplateId(templateId);
        if (obligationIds == null || obligationIds.isEmpty()) return;
        Set<Long> ids = new HashSet<>();
        List<AssessmentTemplateObligation> rows = new ArrayList<>();
        for (Long oid : obligationIds) {
            if (oid == null || !ids.add(oid)) continue;
            rows.add(AssessmentTemplateObligation.builder().templateId(templateId).obligationId(oid).build());
        }
        templateObligations.saveAll(rows);
    }

    private List<AssessmentTemplateDto.ObligationRef> obligationRefs(Long templateId) {
        List<AssessmentTemplateObligation> links = templateObligations.findByTemplateId(templateId);
        if (links.isEmpty()) return List.of();
        Map<Long, Obligation> byId = new HashMap<>();
        for (Obligation o : obligations.findAllById(links.stream().map(AssessmentTemplateObligation::getObligationId).toList())) {
            byId.put(o.getObligationId(), o);
        }
        List<AssessmentTemplateDto.ObligationRef> out = new ArrayList<>();
        for (AssessmentTemplateObligation link : links) {
            Obligation o = byId.get(link.getObligationId());
            if (o == null) continue;
            out.add(AssessmentTemplateDto.ObligationRef.builder()
                .obligationId(o.getObligationId()).title(o.getTitle()).actName(o.getActName())
                .obligationNumber(o.getObligationNumber()).sectionReference(o.getSectionReference()).build());
        }
        return out;
    }

    private Set<Long> openPendingTemplateIds() {
        return adoptionRequests.findByStatusInOrderByCreatedAtDesc(List.of("PENDING_CCO_APPROVAL", "CHANGES_REQUESTED")).stream()
            .map(a -> a.getTemplateId()).collect(java.util.stream.Collectors.toSet());
    }

    private boolean hasOpenPending(Long templateId) {
        return !adoptionRequests.findByTemplateIdAndStatusInOrderByCreatedAtDesc(templateId, List.of("PENDING_CCO_APPROVAL", "CHANGES_REQUESTED")).isEmpty();
    }

    private List<TemplateQuestionDto> questionsOf(AssessmentTemplate t) {
        List<AssessmentTemplateQuestion> links = templateQuestions.findByTemplateIdOrderByOrdinalAsc(t.getTemplateId());
        if (links.isEmpty()) return List.of();
        List<Long> qids = links.stream().map(AssessmentTemplateQuestion::getQuestionId).toList();
        Map<Long, AssessmentQuestion> byId = new HashMap<>();
        for (AssessmentQuestion q : questions.findByQuestionIdIn(qids)) byId.put(q.getQuestionId(), q);
        Map<Integer, String> themeNames = themes.namesById(
            byId.values().stream().map(AssessmentQuestion::getThemeId).toList());
        List<TemplateQuestionDto> out = new ArrayList<>();
        for (AssessmentTemplateQuestion link : links) {
            AssessmentQuestion q = byId.get(link.getQuestionId());
            if (q == null) continue;
            out.add(TemplateQuestionDto.builder()
                .questionId(q.getQuestionId())
                .code(q.getCode())
                .text(q.getText())
                .themeId(q.getThemeId())
                .themeName(q.getThemeId() == null ? null : themeNames.get(q.getThemeId()))
                .responseType(q.getResponseType())
                .criticality(q.getCriticality())
                .evidenceToAttach(q.getEvidenceToAttach())
                .section(link.getSection())
                .ordinal(link.getOrdinal())
                .weight(link.getWeightOverride() != null ? link.getWeightOverride() : q.getWeight())
                .isMandatory(link.getMandatoryOverride() != null ? link.getMandatoryOverride() : q.getIsMandatory())
                .evidenceRequired(link.getEvidenceOverride() != null ? link.getEvidenceOverride() : q.getEvidenceRequired())
                .build());
        }
        return out;
    }

    private static AssessmentTemplateDto.AssessmentTemplateDtoBuilder base(AssessmentTemplate t, boolean pending) {
        boolean adopted = Boolean.TRUE.equals(t.getAdopted());
        return AssessmentTemplateDto.builder()
            .templateId(t.getTemplateId())
            .code(t.getCode())
            .name(t.getName())
            .category(t.getCategory())
            .framework(t.getFramework())
            .appliesTo(t.getAppliesTo())
            .versionNote(t.getVersionNote())
            .description(t.getDescription())
            .version(t.getVersion())
            .approvedVersion(t.getApprovedVersion())
            .pendingApproval(adopted && pending)
            .adopted(t.getAdopted())
            .ownerUserId(t.getOwnerUserId())
            .ownerName(t.getOwnerName())
            .scoring(t.getScoring())
            .approvals(t.getApprovals())
            .createdAt(t.getCreatedAt())
            .updatedAt(t.getUpdatedAt());
    }

    private static Map<String, Object> defaultScoring() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("compliant", 85);
        m.put("partial", 60);
        m.put("nonCompliant", 40);
        return m;
    }

    private static String trim(String s) {
        return s == null ? null : (s.trim().isEmpty() ? null : s.trim());
    }
}
