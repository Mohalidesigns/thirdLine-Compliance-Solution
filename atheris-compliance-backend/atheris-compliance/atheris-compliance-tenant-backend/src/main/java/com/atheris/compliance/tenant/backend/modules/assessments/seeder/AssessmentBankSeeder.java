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
            int casThemes = seedCasThemes();
            themeIds = themeIds();
            int questions = seedQuestions(bank, themeIds);
            int casQuestions = seedCasQuestions(themeIds);
            int templates = seedTemplates(themeIds);
            if (themes + casThemes + questions + casQuestions + templates > 0) {
                log.info("[AssessmentBank] seeded themes={} casThemes={} questions={} casQuestions={} templates={}", themes, casThemes, questions, casQuestions, templates);
            }
        } catch (Throwable e) {
            log.warn("[AssessmentBank] seed skipped: {}", e.getMessage());
        }
    }

    private int seedCasThemes() throws Exception {
        java.util.Set<String> required = new java.util.LinkedHashSet<>();
        Map<String, AssessmentQuestionTheme> existingByName = new LinkedHashMap<>();
        for (AssessmentQuestionTheme theme : themeRepo.findAll()) existingByName.put(theme.getName().toLowerCase(), theme);
        for (String line : new String(new ClassPathResource("assessments/cas_question_bank.tsv").getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
            String[] cells = line.split("\\t", 3);
            if (cells.length == 3) required.add(cells[1].trim());
        }
        int created = 0;
        for (String name : required) {
            if (existingByName.containsKey(name.toLowerCase())) continue;
            AssessmentQuestionTheme saved = themeRepo.save(AssessmentQuestionTheme.builder().name(name).description(name).isActive(true).build());
            existingByName.put(name.toLowerCase(), saved);
            created++;
        }
        return created;
    }

    private int seedThemes(Bank bank) {
        int created = 0;
        for (ThemeRow row : bank.getThemes()) {
            if (row.getName() == null || row.getName().isBlank()) continue;
            var existing = themeRepo.findByNameIgnoreCase(row.getName().trim());
            if (existing.isPresent()) {
                if (row.getDescription() != null && !row.getDescription().equals(existing.get().getDescription())) {
                    existing.get().setDescription(row.getDescription());
                    themeRepo.save(existing.get());
                }
                continue;
            }
            themeRepo.save(AssessmentQuestionTheme.builder()
                .name(row.getName().trim()).description(row.getDescription()).isActive(true).build());
            created++;
        }
        return created;
    }

    private int seedQuestions(Bank bank, Map<String, Integer> themeIds) {
        int created = 0;
        Map<String, AssessmentQuestion> existingByCode = new LinkedHashMap<>();
        for (AssessmentQuestion q : questionRepo.findAll()) if (q.getCode() != null) existingByCode.put(q.getCode().toLowerCase(), q);
        List<AssessmentQuestion> createdQuestions = new ArrayList<>();
        List<AssessmentQuestion> changedQuestions = new ArrayList<>();
        for (QuestionRow row : bank.getQuestions()) {
            if (row.getText() == null || row.getText().isBlank()) continue;
            Integer themeId = row.getTheme() == null ? null : themeIds.get(row.getTheme().trim());
            AssessmentQuestion existing = row.getCode() == null ? null : existingByCode.get(row.getCode().toLowerCase());
            if (existing != null) {
                if (!existing.getText().equals(row.getText().trim())) {
                    existing.setVersion((existing.getVersion() == null ? 1 : existing.getVersion()) + 1);
                    existing.setText(row.getText().trim());
                    existing.setGuidance(row.getGuidance());
                    existing.setThemeId(themeId);
                    existing.setResponseType(row.getType() == null ? "YES_NO" : row.getType());
                    existing.setEvidenceRequired(row.getEvidenceRequired() != null && row.getEvidenceRequired());
                    changedQuestions.add(existing);
                }
                continue;
            }
            AssessmentQuestion createdQuestion = AssessmentQuestion.builder()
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
                .build();
            createdQuestions.add(createdQuestion);
            created++;
            if (row.getCode() != null) existingByCode.put(row.getCode().toLowerCase(), createdQuestion);
        }
        if (!createdQuestions.isEmpty()) questionRepo.saveAll(createdQuestions);
        if (!changedQuestions.isEmpty()) questionRepo.saveAll(changedQuestions);
        return created;
    }

    private int seedCasQuestions(Map<String, Integer> themeIds) throws Exception {
        Map<String, AssessmentQuestion> existingByText = new LinkedHashMap<>();
        for (AssessmentQuestion q : questionRepo.findAll()) existingByText.put(q.getText().trim().toLowerCase(), q);
        Map<Long, AssessmentQuestion> changedById = new LinkedHashMap<>();
        List<String> lines = new String(new ClassPathResource("assessments/cas_question_bank.tsv").getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
            .lines().toList();
        int ordinal = 0;
        int created = 0;
        List<AssessmentQuestion> pending = new ArrayList<>();
        for (String line : lines) {
            String[] cells = line.split("\\t", 3);
            if (cells.length != 3) continue;
            ordinal++;
            String normalizedText = cells[2].trim().toLowerCase();
            AssessmentQuestion existing = existingByText.get(normalizedText);
            if (existing != null) {
                Integer resolvedThemeId = themeIds.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(cells[1].trim()))
                    .map(Map.Entry::getValue).findFirst().orElse(null);
                if (existing.getThemeId() == null && resolvedThemeId != null) {
                    existing.setThemeId(resolvedThemeId);
                    if (existing.getQuestionId() != null) changedById.put(existing.getQuestionId(), existing);
                }
                continue;
            }
            Integer themeId = themeIds.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(cells[1].trim()))
                .map(Map.Entry::getValue).findFirst().orElse(null);
            String code = cells[0].trim();
            String uniqueCode = code + "-%03d".formatted(ordinal);
            pending.add(AssessmentQuestion.builder().code(uniqueCode).text(cells[2].trim()).themeId(themeId)
                .responseType("YES_NO").isMandatory(true).evidenceRequired(false).commentRequired(false).weight(1)
                .status("Active").version(1).build());
            existingByText.put(normalizedText, pending.get(pending.size() - 1));
        }
        if (!pending.isEmpty()) questionRepo.saveAll(pending);
        created = pending.size();
        if (!changedById.isEmpty()) questionRepo.saveAll(changedById.values());
        return created;
    }

    private int seedTemplates(Map<String, Integer> themeIds) throws Exception {
        int created = 0;
        Map<String, AssessmentTemplate> existingCodes = new LinkedHashMap<>();
        Map<Long, AssessmentTemplate> adoptedTemplates = new LinkedHashMap<>();
        for (AssessmentTemplate t : templateRepo.findAll()) {
            if ("ADOPTED".equals(t.getSource()) && !Boolean.TRUE.equals(t.getAdopted())) {
                t.setAdopted(true);
                adoptedTemplates.put(t.getTemplateId(), t);
            }
            if (Boolean.TRUE.equals(t.getAdopted())) adoptedTemplates.put(t.getTemplateId(), t);
            if (t.getCode() != null) existingCodes.put(t.getCode().toLowerCase(), t);
        }
        List<String> lines = new String(new ClassPathResource("assessments/assessment_templates.tsv").getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
            .lines().toList();
        Map<Integer, List<AssessmentQuestion>> questionsByTheme = new LinkedHashMap<>();
        for (AssessmentQuestion question : questionRepo.findAll()) {
            if (question.getThemeId() != null) questionsByTheme.computeIfAbsent(question.getThemeId(), ignored -> new ArrayList<>()).add(question);
        }
        for (String line : lines) {
            String[] row = line.split("\\t", 6);
            if (row.length != 6 || row[1].isBlank()) continue;
            String code = trim(row[0]);
            if (code == null) continue;
            AssessmentTemplate template = existingCodes.get(code.toLowerCase());
            if (template == null) {
                template = AssessmentTemplate.builder().code(code).scoring(defaultScoring()).source("BUNDLED").adopted(false).build();
                created++;
            }
            template.setName(row[1].trim());
            template.setCategory(row[2].trim());
            template.setFramework(row[3].trim());
            template.setDescription(row[4].trim());
            if (template.getScoring() == null) template.setScoring(defaultScoring());
            if ("ADOPTED".equals(template.getSource())) template.setAdopted(true);
            if (!Boolean.TRUE.equals(template.getAdopted())) template.setStatus("APPROVED");
            if (!"ADOPTED".equals(template.getSource())) template.setSource("BUNDLED");
            template = templateRepo.save(template);
            if (Boolean.TRUE.equals(template.getAdopted())) adoptedTemplates.put(template.getTemplateId(), template);
            if (!Boolean.TRUE.equals(template.getAdopted())) {
                seedTemplateQuestions(template.getTemplateId(), row[5], themeIds, questionsByTheme);
            }
            existingCodes.put(code.toLowerCase(), template);
        }
        return created;
    }

    private void seedTemplateQuestions(Long templateId, String sectionData, Map<String, Integer> themeIds,
                                       Map<Integer, List<AssessmentQuestion>> questionsByTheme) {
        List<AssessmentTemplateQuestion> links = new ArrayList<>();
        List<AssessmentTemplateQuestion> existingLinks = templateQuestionRepo.findByTemplateIdOrderByOrdinalAsc(templateId);
        java.util.Set<Long> existingQuestionIds = existingLinks.stream().map(AssessmentTemplateQuestion::getQuestionId)
            .collect(java.util.stream.Collectors.toSet());
        int ordinal = 0;
        for (String sectionValue : sectionData.split(";")) {
            String[] parts = sectionValue.split("=", 2);
            if (parts.length != 2) continue;
            String section = parts[0].trim();
            List<Integer> resolved = new ArrayList<>();
            for (String name : parts[1].split("\\|")) {
                Integer id = themeIds.get(name == null ? null : name.trim());
                if (id != null) resolved.add(id);
            }
            if (resolved.isEmpty()) continue;
            for (Integer themeId : resolved) {
                for (AssessmentQuestion q : questionsByTheme.getOrDefault(themeId, List.of())) {
                    if (!existingQuestionIds.add(q.getQuestionId())) continue;
                    links.add(AssessmentTemplateQuestion.builder()
                        .templateId(templateId).questionId(q.getQuestionId())
                        .section(section).ordinal(ordinal++).build());
                }
            }
        }
        if (!links.isEmpty()) {
            int nextOrdinal = existingLinks.stream().map(AssessmentTemplateQuestion::getOrdinal).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(-1) + 1;
            for (AssessmentTemplateQuestion link : links) link.setOrdinal(nextOrdinal++);
            templateQuestionRepo.saveAll(links);
        }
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

}
