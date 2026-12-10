package com.atheris.compliance.tenant.backend.modules.assessments.seeder;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestionTheme;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplateQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionThemeRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@Order(23)
@Slf4j
@RequiredArgsConstructor
public class AssessmentBankSeeder implements ApplicationRunner {

    private final AssessmentQuestionThemeRepository themeRepo;
    private final AssessmentQuestionRepository questionRepo;
    private final AssessmentTemplateRepository templateRepo;
    private final AssessmentTemplateQuestionRepository templateQuestionRepo;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int casThemes = seedCasThemes();
            Map<String, Integer> themeIds = themeIds();
            int casQuestions = seedCasQuestions(themeIds);
            int templates = seedTemplates(themeIds);
            if (casThemes + casQuestions + templates > 0) {
                log.info("[AssessmentBank] seeded casThemes={} casQuestions={} templates={}", casThemes, casQuestions, templates);
            }
        } catch (Throwable e) {
            log.warn("[AssessmentBank] seed skipped: {}", e.getMessage());
        }
    }

    private int seedCasThemes() throws Exception {
        Set<String> required = new LinkedHashSet<>();
        Map<String, AssessmentQuestionTheme> existingByName = new LinkedHashMap<>();
        for (AssessmentQuestionTheme theme : themeRepo.findAll()) existingByName.put(theme.getName().toLowerCase(), theme);
        for (String line : casLines()) {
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

    private int seedCasQuestions(Map<String, Integer> themeIds) throws Exception {
        Map<String, AssessmentQuestion> existingByText = new LinkedHashMap<>();
        for (AssessmentQuestion q : questionRepo.findAll()) existingByText.put(q.getText().trim().toLowerCase(), q);
        Map<Long, AssessmentQuestion> changedById = new LinkedHashMap<>();
        int ordinal = 0;
        List<AssessmentQuestion> pending = new ArrayList<>();
        for (String line : casLines()) {
            String[] cells = line.split("\\t", 3);
            if (cells.length != 3) continue;
            ordinal++;
            String normalizedText = cells[2].trim().toLowerCase();
            AssessmentQuestion existing = existingByText.get(normalizedText);
            if (existing != null) {
                Integer resolvedThemeId = resolveThemeId(themeIds, cells[1]);
                if (existing.getThemeId() == null && resolvedThemeId != null) {
                    existing.setThemeId(resolvedThemeId);
                    if (existing.getQuestionId() != null) changedById.put(existing.getQuestionId(), existing);
                }
                continue;
            }
            Integer themeId = resolveThemeId(themeIds, cells[1]);
            String code = cells[0].trim();
            String uniqueCode = code + "-%03d".formatted(ordinal);
            AssessmentQuestion created = AssessmentQuestion.builder().code(uniqueCode).text(cells[2].trim()).themeId(themeId)
                .responseType("YES_NO").isMandatory(true).evidenceRequired(false).commentRequired(false).weight(1)
                .status("Active").version(1).build();
            pending.add(created);
            existingByText.put(normalizedText, created);
        }
        if (!pending.isEmpty()) questionRepo.saveAll(pending);
        if (!changedById.isEmpty()) questionRepo.saveAll(changedById.values());
        return pending.size();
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
        Map<Integer, List<AssessmentQuestion>> questionsByTheme = new LinkedHashMap<>();
        for (AssessmentQuestion question : questionRepo.findAll()) {
            if (question.getThemeId() != null) questionsByTheme.computeIfAbsent(question.getThemeId(), ignored -> new ArrayList<>()).add(question);
        }
        for (String line : templateLines()) {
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
        Set<Long> existingQuestionIds = new LinkedHashSet<>();
        for (AssessmentTemplateQuestion link : existingLinks) existingQuestionIds.add(link.getQuestionId());
        for (String sectionValue : sectionData.split(";")) {
            String[] parts = sectionValue.split("=", 2);
            if (parts.length != 2) continue;
            String section = parts[0].trim();
            List<Integer> resolved = new ArrayList<>();
            for (String name : parts[1].split("\\|")) {
                Integer id = resolveThemeId(themeIds, name);
                if (id != null) resolved.add(id);
            }
            if (resolved.isEmpty()) continue;
            for (Integer themeId : resolved) {
                for (AssessmentQuestion q : questionsByTheme.getOrDefault(themeId, List.of())) {
                    if (!existingQuestionIds.add(q.getQuestionId())) continue;
                    links.add(AssessmentTemplateQuestion.builder()
                        .templateId(templateId).questionId(q.getQuestionId())
                        .section(section).ordinal(0).build());
                }
            }
        }
        if (!links.isEmpty()) {
            int nextOrdinal = 0;
            for (AssessmentTemplateQuestion link : existingLinks) {
                if (link.getOrdinal() != null && link.getOrdinal() >= nextOrdinal) nextOrdinal = link.getOrdinal() + 1;
            }
            for (AssessmentTemplateQuestion link : links) link.setOrdinal(nextOrdinal++);
            templateQuestionRepo.saveAll(links);
        }
    }

    private List<String> casLines() throws Exception {
        return new String(new ClassPathResource("assessments/cas_question_bank.tsv").getInputStream().readAllBytes(), StandardCharsets.UTF_8)
            .lines().toList();
    }

    private List<String> templateLines() throws Exception {
        return new String(new ClassPathResource("assessments/assessment_templates.tsv").getInputStream().readAllBytes(), StandardCharsets.UTF_8)
            .lines().toList();
    }

    private static Integer resolveThemeId(Map<String, Integer> themeIds, String name) {
        if (name == null) return null;
        String trimmed = name.trim();
        return themeIds.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(trimmed))
            .map(Map.Entry::getValue).findFirst().orElse(null);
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

}
