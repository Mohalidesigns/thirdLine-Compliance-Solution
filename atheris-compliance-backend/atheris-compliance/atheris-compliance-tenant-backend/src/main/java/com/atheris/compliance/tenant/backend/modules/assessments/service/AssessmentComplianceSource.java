package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentResponseRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.atheris.compliance.tenant.backend.modules.sources.entity.SourceControl;
import com.atheris.compliance.tenant.backend.modules.sources.repository.SourceControlRepository;
import lombok.RequiredArgsConstructor;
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
public class AssessmentComplianceSource {

    private static final Set<String> ACCEPTED = Set.of("FINALISED", "CLOSED");
    private static final String PARTIAL = "PARTIAL";

    private final AssessmentResponseRepository responses;
    private final AssessmentInstanceRepository instances;
    private final AssessmentQuestionRepository questions;
    private final AssessmentTemplateRepository templates;
    private final SourceControlRepository sourceControls;

    @Transactional(readOnly = true)
    public Map<Integer, String> controlDowngrades(Collection<Integer> controlIds) {
        if (controlIds == null || controlIds.isEmpty()) return Map.of();
        Set<Integer> wanted = new HashSet<>(controlIds);
        List<AssessmentInstance> accepted = instances.findByStatusIn(new ArrayList<>(ACCEPTED));
        if (accepted.isEmpty()) return Map.of();
        Set<Long> templateIds = new HashSet<>();
        for (AssessmentInstance i : accepted) templateIds.add(i.getTemplateId());
        Map<Long, Long> sourceByTemplate = new HashMap<>();
        for (AssessmentTemplate t : templates.findAllById(templateIds)) {
            if (t.getSourceId() != null) sourceByTemplate.put(t.getTemplateId(), t.getSourceId());
        }
        if (sourceByTemplate.isEmpty()) return Map.of();
        Map<Long, List<AssessmentInstance>> bySource = new HashMap<>();
        for (AssessmentInstance i : accepted) {
            Long sid = sourceByTemplate.get(i.getTemplateId());
            if (sid != null) bySource.computeIfAbsent(sid, k -> new ArrayList<>()).add(i);
        }
        Map<Integer, String> out = new HashMap<>();
        for (Map.Entry<Long, List<AssessmentInstance>> e : bySource.entrySet()) {
            if (!hasDowngrade(e.getValue())) continue;
            for (SourceControl sc : sourceControls.findBySourceId(e.getKey())) {
                if (wanted.contains(sc.getControlId())) out.put(sc.getControlId(), PARTIAL);
            }
        }
        return out;
    }

    private boolean hasDowngrade(List<AssessmentInstance> sourceInstances) {
        List<Long> ids = sourceInstances.stream().map(AssessmentInstance::getInstanceId).toList();
        List<AssessmentResponse> rows = responses.findByInstanceIdInOrderByInstanceIdAscOrdinalAsc(ids);
        if (rows.isEmpty()) return false;
        Map<Long, AssessmentQuestion> byId = new HashMap<>();
        for (AssessmentQuestion q : questions.findByQuestionIdIn(rows.stream().map(AssessmentResponse::getQuestionId).toList())) {
            byId.put(q.getQuestionId(), q);
        }
        for (AssessmentResponse r : rows) {
            if (Boolean.TRUE.equals(r.getNotApplicable())) continue;
            AssessmentQuestion q = byId.get(r.getQuestionId());
            String verdict = verdictOf(q == null ? null : q.getResponseType(), r.getResponseValue());
            if ("Failed".equals(verdict) || "Partial".equals(verdict)) return true;
        }
        return false;
    }

    private static String verdictOf(String responseType, String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        return switch (responseType == null ? "" : responseType) {
            case "YES_NO" -> v.equalsIgnoreCase("yes") || v.equalsIgnoreCase("true") ? "Passed" : "Failed";
            case "YES_NO_PARTIAL" -> {
                if (v.equalsIgnoreCase("yes")) yield "Passed";
                if (v.equalsIgnoreCase("partially") || v.equalsIgnoreCase("partial")) yield "Partial";
                yield "Failed";
            }
            default -> null;
        };
    }
}
