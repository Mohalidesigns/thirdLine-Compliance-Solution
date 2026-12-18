package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentQuestionDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentQuestionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.controls.entity.Control;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlRepository;
import com.atheris.compliance.tenant.backend.modules.obligations.entity.Obligation;
import com.atheris.compliance.tenant.backend.modules.obligations.repository.ObligationRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AssessmentQuestionService {

    private final AssessmentQuestionRepository repo;
    private final AssessmentTemplateQuestionRepository templateQuestions;
    private final AssessmentQuestionThemeService themes;
    private final ControlRepository controls;
    private final ObligationRepository obligations;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Page<AssessmentQuestionDto> search(String q, Integer themeId, String responseType, String status,
                                              int page, int size) {
        Specification<AssessmentQuestion> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.or(cb.like(cb.lower(root.get("text")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("code"), "")), like)));
            }
            if (themeId != null) ps.add(cb.equal(root.get("themeId"), themeId));
            if (responseType != null && !responseType.isBlank()) ps.add(cb.equal(root.get("responseType"), responseType));
            if (status != null && !status.isBlank()) ps.add(cb.equal(root.get("status"), status));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<AssessmentQuestion> rows = repo.findAll(spec,
            PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "questionId")));
        return decorate(rows);
    }

    @Transactional(readOnly = true)
    public AssessmentQuestionDto get(Long id) {
        AssessmentQuestion q = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Question not found: " + id));
        return decorateOne(q);
    }

    @Transactional
    public AssessmentQuestionDto create(AssessmentQuestionRequest req, Integer userId) {
        String text = req.getText() == null ? "" : req.getText().trim();
        if (text.isBlank()) throw ApiException.badRequest("text_required", "Question text is required");
        String code = trim(req.getCode());
        AssessmentQuestion q = AssessmentQuestion.builder()
            .code(code)
            .text(text)
            .themeId(resolveTheme(req.getThemeId()))
            .responseType(req.getResponseType() == null || req.getResponseType().isBlank() ? "YES_NO_PARTIAL" : req.getResponseType())
            .options(req.getOptions())
            .criticality(req.getCriticality() == null || req.getCriticality().isBlank() ? "Standard" : req.getCriticality())
            .evidenceToAttach(trim(req.getEvidenceToAttach()))
            .isMandatory(req.getIsMandatory() == null || req.getIsMandatory())
            .evidenceRequired(req.getEvidenceRequired() != null && req.getEvidenceRequired())
            .commentRequired(req.getCommentRequired() != null && req.getCommentRequired())
            .weight(req.getWeight() == null ? 1 : req.getWeight())
            .status(req.getStatus() == null || req.getStatus().isBlank() ? "Active" : req.getStatus())
            .version(1)
            .createdByUserId(userId)
            .build();
        AssessmentQuestion saved = repo.save(q);
        if (saved.getCode() == null) {
            saved.setCode("QST-%04d".formatted(saved.getQuestionId()));
            saved = repo.save(saved);
        }
        audit.logCurrentUser("assessment_question_created", "assessment_question", saved.getQuestionId(),
            Map.of("code", safe(saved.getCode()), "text", saved.getText()));
        return decorateOne(saved);
    }

    @Transactional
    public AssessmentQuestionDto update(Long id, AssessmentQuestionRequest req) {
        AssessmentQuestion q = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Question not found: " + id));
        if (req.getText() != null) {
            String text = req.getText().trim();
            if (text.isBlank()) throw ApiException.badRequest("text_required", "Question text is required");
            if (!text.equals(q.getText())) {
                q.setText(text);
                q.setVersion((q.getVersion() == null ? 1 : q.getVersion()) + 1);
            }
        }
        if (req.getCode() != null && !java.util.Objects.equals(trim(req.getCode()), q.getCode())) {
            q.setCode(trim(req.getCode()));
            q.setVersion((q.getVersion() == null ? 1 : q.getVersion()) + 1);
        }
        if (req.getThemeId() != null) q.setThemeId(resolveTheme(req.getThemeId()));
        if (req.getResponseType() != null && !req.getResponseType().isBlank() && !req.getResponseType().equals(q.getResponseType())) {
            q.setResponseType(req.getResponseType());
            q.setVersion((q.getVersion() == null ? 1 : q.getVersion()) + 1);
        }
        if (req.getOptions() != null && !req.getOptions().equals(q.getOptions())) {
            q.setOptions(req.getOptions());
            q.setVersion((q.getVersion() == null ? 1 : q.getVersion()) + 1);
        }
        if (req.getCriticality() != null && !req.getCriticality().isBlank() && !req.getCriticality().equals(q.getCriticality())) {
            q.setCriticality(req.getCriticality());
            q.setVersion((q.getVersion() == null ? 1 : q.getVersion()) + 1);
        }
        if (req.getEvidenceToAttach() != null && !java.util.Objects.equals(trim(req.getEvidenceToAttach()), q.getEvidenceToAttach())) {
            q.setEvidenceToAttach(trim(req.getEvidenceToAttach()));
            q.setVersion((q.getVersion() == null ? 1 : q.getVersion()) + 1);
        }
        if (req.getIsMandatory() != null) q.setIsMandatory(req.getIsMandatory());
        if (req.getEvidenceRequired() != null) q.setEvidenceRequired(req.getEvidenceRequired());
        if (req.getCommentRequired() != null) q.setCommentRequired(req.getCommentRequired());
        if (req.getWeight() != null) q.setWeight(req.getWeight());
        if (req.getStatus() != null && !req.getStatus().isBlank()) q.setStatus(req.getStatus());
        AssessmentQuestion saved = repo.save(q);
        audit.logCurrentUser("assessment_question_updated", "assessment_question", saved.getQuestionId(),
            Map.of("code", safe(saved.getCode())));
        return decorateOne(saved);
    }

    @Transactional
    public void archive(Long id) {
        AssessmentQuestion q = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Question not found: " + id));
        q.setStatus("Archived");
        repo.save(q);
        audit.logCurrentUser("assessment_question_archived", "assessment_question", id, Map.of());
    }

    @Transactional(readOnly = true)
    public List<AssessmentQuestion> byIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return repo.findByQuestionIdIn(ids);
    }

    private Integer resolveTheme(Integer themeId) {
        if (themeId == null) return null;
        if (!themes.namesById(Set.of(themeId)).containsKey(themeId)) {
            throw ApiException.badRequest("unknown_theme", "Unknown question theme: " + themeId);
        }
        return themeId;
    }

    private Page<AssessmentQuestionDto> decorate(Page<AssessmentQuestion> rows) {
        Map<Integer, String> themeNames = themes.namesById(rows.map(AssessmentQuestion::getThemeId).toList());
        Map<Long, String> obligationTitles = obligationTitles(rows.map(AssessmentQuestion::getLinkedObligationId).toList());
        Map<Integer, String> controlNames = controlNames(rows.map(AssessmentQuestion::getLinkedControlId).toList());
        return rows.map(q -> build(q, themeNames, obligationTitles, controlNames));
    }

    private AssessmentQuestionDto decorateOne(AssessmentQuestion q) {
        Map<Integer, String> themeNames = themes.namesById(q.getThemeId() == null ? List.of() : List.of(q.getThemeId()));
        Map<Long, String> obligationTitles = obligationTitles(q.getLinkedObligationId() == null ? List.of() : List.of(q.getLinkedObligationId()));
        Map<Integer, String> controlNames = controlNames(q.getLinkedControlId() == null ? List.of() : List.of(q.getLinkedControlId()));
        return build(q, themeNames, obligationTitles, controlNames);
    }

    private AssessmentQuestionDto build(AssessmentQuestion q, Map<Integer, String> themeNames,
                                        Map<Long, String> obligationTitles, Map<Integer, String> controlNames) {
        return AssessmentQuestionDto.builder()
            .questionId(q.getQuestionId())
            .code(q.getCode())
            .text(q.getText())
            .themeId(q.getThemeId())
            .themeName(q.getThemeId() == null ? null : themeNames.get(q.getThemeId()))
            .responseType(q.getResponseType())
            .options(q.getOptions())
            .criticality(q.getCriticality())
            .evidenceToAttach(q.getEvidenceToAttach())
            .isMandatory(q.getIsMandatory())
            .evidenceRequired(q.getEvidenceRequired())
            .commentRequired(q.getCommentRequired())
            .weight(q.getWeight())
            .linkedObligationId(q.getLinkedObligationId())
            .linkedObligationTitle(q.getLinkedObligationId() == null ? null : obligationTitles.get(q.getLinkedObligationId()))
            .linkedControlId(q.getLinkedControlId())
            .linkedControlName(q.getLinkedControlId() == null ? null : controlNames.get(q.getLinkedControlId()))
            .status(q.getStatus())
            .version(q.getVersion())
            .usedInTemplates(templateQuestions.countByQuestionId(q.getQuestionId()))
            .build();
    }

    private Map<Long, String> obligationTitles(List<Long> ids) {
        Set<Long> nonNull = new HashSet<>();
        for (Long id : ids) if (id != null) nonNull.add(id);
        if (nonNull.isEmpty()) return Map.of();
        Map<Long, String> out = new HashMap<>();
        for (Obligation o : obligations.findAllById(nonNull)) {
            out.put(o.getObligationId(), o.getTitle() != null ? o.getTitle() : o.getName());
        }
        return out;
    }

    private Map<Integer, String> controlNames(List<Integer> ids) {
        Set<Integer> nonNull = new HashSet<>();
        for (Integer id : ids) if (id != null) nonNull.add(id);
        if (nonNull.isEmpty()) return Map.of();
        Map<Integer, String> out = new HashMap<>();
        for (Control c : controls.findAllById(nonNull)) out.put(c.getControlId(), c.getName());
        return out;
    }

    private static String trim(String s) {
        return s == null ? null : (s.trim().isEmpty() ? null : s.trim());
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
