package com.atheris.compliance.tenant.backend.modules.assessments.seeder;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestionTheme;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionThemeRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@Order(23)
@Slf4j
@RequiredArgsConstructor
public class AssessmentBankSeeder implements ApplicationRunner {

    private final ObjectMapper mapper;
    private final AssessmentQuestionThemeRepository themeRepo;
    private final AssessmentQuestionRepository questionRepo;
    private final AssessmentTemplateRepository templateRepo;
    private final AssessmentTemplateQuestionRepository templateQuestionRepo;

    @Override
    public void run(ApplicationArguments args) {
        try {
            Bank bank = mapper.readValue(
                new ClassPathResource("assessments/assessment_question_bank.json").getInputStream(), Bank.class);
            int themes = seedThemes(bank);
            Map<String, Integer> themeIds = themeIds();
            int questions = seedQuestions(bank, themeIds);
            int templates = seedTemplates(bank, themeIds);
            if (themes + questions + templates > 0) {
                log.info("[AssessmentBank] seeded themes={} questions={} templates={}", themes, questions, templates);
            }
        } catch (Throwable e) {
            log.warn("[AssessmentBank] seed skipped: {}", e.getMessage());
        }
    }

    private int seedThemes(Bank bank) {
        int created = 0;
        for (ThemeRow row : bank.getThemes()) {
            if (row.getName() == null || row.getName().isBlank()) continue;
            if (themeRepo.findByNameIgnoreCase(row.getName().trim()).isPresent()) continue;
            themeRepo.save(AssessmentQuestionTheme.builder()
                .name(row.getName().trim()).description(row.getDescription()).isActive(true).build());
            created++;
        }
        return created;
    }

    private int seedQuestions(Bank bank, Map<String, Integer> themeIds) {
        int created = 0;
        java.util.Set<String> existingCodes = new java.util.HashSet<>();
        for (AssessmentQuestion q : questionRepo.findAll()) {
            if (q.getCode() != null) existingCodes.add(q.getCode().toLowerCase());
        }
        for (QuestionRow row : bank.getQuestions()) {
            if (row.getText() == null || row.getText().isBlank()) continue;
            if (row.getCode() != null && existingCodes.contains(row.getCode().toLowerCase())) continue;
            Integer themeId = row.getTheme() == null ? null : themeIds.get(row.getTheme().trim());
            questionRepo.save(AssessmentQuestion.builder()
                .code(trim(row.getCode()))
                .text(row.getText().trim())
                .guidance(row.getGuidance())
                .themeId(themeId)
                .responseType(row.getType() == null ? "YES_NO" : row.getType())
                .isMandatory(true)
                .evidenceRequired(row.getEvidenceRequired() != null && row.getEvidenceRequired())
                .commentRequired(false)
                .weight(1)
                .status("Active")
                .version(1)
                .build());
            created++;
        }
        return created;
    }

    private int seedTemplates(Bank bank, Map<String, Integer> themeIds) {
        int created = 0;
        java.util.Set<String> existingCodes = new java.util.HashSet<>();
        for (AssessmentTemplate t : templateRepo.findAll()) {
            if (t.getCode() != null) existingCodes.add(t.getCode().toLowerCase());
        }
        for (TemplateRow row : bank.getTemplates()) {
            if (row.getName() == null || row.getName().isBlank()) continue;
            String code = trim(row.getCode());
            if (code != null && existingCodes.contains(code.toLowerCase())) continue;
            AssessmentTemplate template = templateRepo.save(AssessmentTemplate.builder()
                .code(code)
                .name(row.getName().trim())
                .category(row.getCategory())
                .framework(row.getFramework())
                .description(row.getDescription())
                .scoring(defaultScoring())
                .status("DRAFT")
                .source("BUNDLED")
                .build());
            seedTemplateQuestions(template.getTemplateId(), row, themeIds);
            created++;
        }
        return created;
    }

    private void seedTemplateQuestions(Long templateId, TemplateRow row, Map<String, Integer> themeIds) {
        List<AssessmentTemplateQuestion> links = new ArrayList<>();
        if (row.getSections() == null) return;
        int ordinal = 0;
        for (SectionRow section : row.getSections()) {
            List<String> themeNames = new ArrayList<>();
            if (section.getTheme() != null) themeNames.add(section.getTheme());
            if (section.getThemes() != null) themeNames.addAll(section.getThemes());
            List<Integer> resolved = new ArrayList<>();
            for (String name : themeNames) {
                Integer id = themeIds.get(name == null ? null : name.trim());
                if (id != null) resolved.add(id);
            }
            if (resolved.isEmpty()) continue;
            for (Integer themeId : resolved) {
                for (AssessmentQuestion q : questionRepo.findByThemeId(themeId)) {
                    links.add(AssessmentTemplateQuestion.builder()
                        .templateId(templateId).questionId(q.getQuestionId())
                        .section(section.getName()).ordinal(ordinal++).build());
                }
            }
        }
        if (!links.isEmpty()) templateQuestionRepo.saveAll(links);
    }

    private Map<String, Integer> themeIds() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (AssessmentQuestionTheme t : themeRepo.findAll()) out.put(t.getName(), t.getThemeId());
        return out;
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

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class Bank {
        private List<ThemeRow> themes = new ArrayList<>();
        private List<QuestionRow> questions = new ArrayList<>();
        private List<TemplateRow> templates = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ThemeRow { private String name; private String description; }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class QuestionRow {
        private String code; private String theme; private String type; private String text;
        private String guidance; private Boolean evidenceRequired;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class TemplateRow {
        private String code; private String name; private String category; private String framework;
        private String description; private List<SectionRow> sections = new ArrayList<>();
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class SectionRow {
        private String name; private String theme; private List<String> themes;
    }
}
