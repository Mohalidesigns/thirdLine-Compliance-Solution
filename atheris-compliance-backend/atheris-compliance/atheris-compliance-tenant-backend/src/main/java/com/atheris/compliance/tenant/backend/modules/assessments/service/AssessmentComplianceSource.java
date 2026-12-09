package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentQuestionRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentResponseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AssessmentComplianceSource {

    private static final Set<String> ACCEPTED = Set.of("SUBMITTED", "REVIEWED", "CLOSED");

    private final AssessmentResponseRepository responses;
    private final AssessmentInstanceRepository instances;
    private final AssessmentQuestionRepository questions;

    @Transactional(readOnly = true)
    public Map<Integer, String> controlResults(Collection<Integer> controlIds) {
        if (controlIds == null || controlIds.isEmpty()) return Map.of();
        List<AssessmentQuestion> linked = questions.findByLinkedControlIdIn(controlIds);
        if (linked.isEmpty()) return Map.of();
        Map<Long, Integer> controlByQuestion = new HashMap<>();
        Map<Long, String> typeByQuestion = new HashMap<>();
        for (AssessmentQuestion q : linked) {
            controlByQuestion.put(q.getQuestionId(), q.getLinkedControlId());
            typeByQuestion.put(q.getQuestionId(), q.getResponseType());
        }
        List<AssessmentResponse> rows = responses.findByQuestionIdIn(controlByQuestion.keySet());
        if (rows.isEmpty()) return Map.of();
        Set<Long> instanceIds = new HashSet<>();
        for (AssessmentResponse r : rows) instanceIds.add(r.getInstanceId());
        Set<Long> accepted = new HashSet<>();
        for (AssessmentInstance inst : instances.findAllById(instanceIds)) {
            if (ACCEPTED.contains(inst.getStatus())) accepted.add(inst.getInstanceId());
        }
        Map<Integer, String> out = new HashMap<>();
        for (AssessmentResponse r : rows) {
            if (!accepted.contains(r.getInstanceId())) continue;
            if (Boolean.TRUE.equals(r.getNotApplicable())) continue;
            Integer controlId = controlByQuestion.get(r.getQuestionId());
            if (controlId == null) continue;
            String verdict = verdictOf(typeByQuestion.get(r.getQuestionId()), r.getResponseValue());
            if (verdict == null) continue;
            out.put(controlId, verdict);
        }
        return out;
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

    @Transactional(readOnly = true)
    public List<String> appliedInstanceStatuses() {
        return List.copyOf(ACCEPTED);
    }
}
