package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.QuestionThemeDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.QuestionThemeRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestionTheme;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionThemeRepository;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AssessmentQuestionThemeService {

    private final AssessmentQuestionThemeRepository repo;
    private final AssessmentQuestionRepository questions;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<QuestionThemeDto> list(boolean activeOnly) {
        List<AssessmentQuestionTheme> rows = activeOnly
            ? repo.findByIsActiveTrueOrderByNameAsc() : repo.findAllByOrderByNameAsc();
        return rows.stream()
            .map(t -> QuestionThemeDto.builder()
                .themeId(t.getThemeId())
                .name(t.getName())
                .description(t.getDescription())
                .isActive(t.getIsActive())
                .usedBy(questions.countByThemeId(t.getThemeId()))
                .build())
            .toList();
    }

    @Transactional
    public QuestionThemeDto create(QuestionThemeRequest req) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isBlank()) throw ApiException.badRequest("name_required", "Theme name is required");
        if (repo.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("theme_exists", "A theme named \"" + name + "\" already exists");
        }
        AssessmentQuestionTheme saved = repo.save(AssessmentQuestionTheme.builder()
            .name(name).description(req.getDescription()).isActive(true).build());
        audit.logCurrentUser("assessment_theme_created", "assessment_theme", saved.getThemeId().longValue(),
            Map.of("name", name));
        return toDto(saved);
    }

    @Transactional
    public QuestionThemeDto update(Integer id, QuestionThemeRequest req) {
        AssessmentQuestionTheme theme = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Theme not found: " + id));
        if (req.getName() != null && !req.getName().trim().isBlank()) {
            String name = req.getName().trim();
            if (!name.equalsIgnoreCase(theme.getName()) && repo.existsByNameIgnoreCase(name)) {
                throw ApiException.conflict("theme_exists", "A theme named \"" + name + "\" already exists");
            }
            theme.setName(name);
        }
        if (req.getDescription() != null) theme.setDescription(req.getDescription());
        AssessmentQuestionTheme saved = repo.save(theme);
        audit.logCurrentUser("assessment_theme_updated", "assessment_theme", saved.getThemeId().longValue(),
            Map.of("name", saved.getName() == null ? "" : saved.getName()));
        return toDto(saved);
    }

    @Transactional
    public void disable(Integer id) {
        AssessmentQuestionTheme theme = repo.findById(id)
            .orElseThrow(() -> ApiException.notFound("Theme not found: " + id));
        theme.setIsActive(false);
        repo.save(theme);
        audit.logCurrentUser("assessment_theme_disabled", "assessment_theme", id.longValue(), Map.of());
    }

    @Transactional(readOnly = true)
    public Integer require(String name) {
        if (name == null || name.isBlank()) return null;
        return repo.findByNameIgnoreCase(name.trim())
            .map(AssessmentQuestionTheme::getThemeId)
            .orElseThrow(() -> ApiException.badRequest("unknown_theme", "Unknown question theme: " + name));
    }

    @Transactional
    public Integer resolveOrCreate(String name) {
        if (name == null || name.isBlank()) return null;
        String trimmed = name.trim();
        return repo.findByNameIgnoreCase(trimmed)
            .map(AssessmentQuestionTheme::getThemeId)
            .orElseGet(() -> {
                AssessmentQuestionTheme saved = repo.save(AssessmentQuestionTheme.builder()
                    .name(trimmed).isActive(true).build());
                log.info("[AssessmentTheme] registered theme from seed: {}", trimmed);
                return saved.getThemeId();
            });
    }

    @Transactional(readOnly = true)
    public Map<Integer, String> namesById(Collection<Integer> themeIds) {
        if (themeIds == null || themeIds.isEmpty()) return Map.of();
        Map<Integer, String> out = new HashMap<>();
        for (AssessmentQuestionTheme t : repo.findAllById(new HashSet<>(themeIds))) {
            out.put(t.getThemeId(), t.getName());
        }
        return out;
    }

    private static QuestionThemeDto toDto(AssessmentQuestionTheme t) {
        return QuestionThemeDto.builder()
            .themeId(t.getThemeId()).name(t.getName()).description(t.getDescription())
            .isActive(t.getIsActive()).build();
    }
}
