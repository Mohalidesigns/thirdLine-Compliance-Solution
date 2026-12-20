package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstanceObligation;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentQuestion;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentResponse;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceObligationRepository;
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

    private static final Set<String> ACCEPTED = Set.of("FINALISED", "CLOSED");

    private final AssessmentResponseRepository responses;
    private final AssessmentInstanceRepository instances;
    private final AssessmentQuestionRepository questions;
    private final AssessmentInstanceObligationRepository instanceObligations;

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
        Set<Long> accepted = acceptedInstanceIds(rows.stream().map(AssessmentResponse::getInstanceId).toList());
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

    @Transactional(readOnly = true)
    public Map<Long, String> obligationResults(Collection<Long> obligationIds) {
        if (obligationIds == null || obligationIds.isEmpty()) return Map.of();
        List<AssessmentInstanceObligation> rows = instanceObligations.findByObligationIdIn(obligationIds);
        if (rows.isEmpty()) return Map.of();
        Set<Long> accepted = acceptedInstanceIds(rows.stream().map(AssessmentInstanceObligation::getInstanceId).distinct().toList());
        Map<Long, String> out = new HashMap<>();
        for (AssessmentInstanceObligation row : rows) {
            if (!accepted.contains(row.getInstanceId())) continue;
            String rating = row.getRating();
            if (rating == null || rating.isBlank()) continue;
            out.put(row.getObligationId(), rating);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public void refreshInstanceObligationRatings(Long instanceId) {
        AssessmentInstance inst = instances.findById(instanceId).orElse(null);
        if (inst == null) return;
        List<AssessmentInstanceObligation> links = instanceObligations.findByInstanceId(instanceId);
        if (links.isEmpty()) return;
        List<AssessmentResponse> rows = responses.findByInstanceIdOrderByOrdinalAsc(instanceId);
        Map<Long, AssessmentQuestion> byId = new HashMap<>();
        for (AssessmentQuestion q : questions.findByQuestionIdIn(rows.stream().map(AssessmentResponse::getQuestionId).toList())) {
            byId.put(q.getQuestionId(), q);
        }
        String overall = ratingOf(rows, byId);
        for (AssessmentInstanceObligation link : links) {
            link.setRating(overall);
        }
        instanceObligations.saveAll(links);
    }

    private String ratingOf(List<AssessmentResponse> rows, Map<Long, AssessmentQuestion> byId) {
        boolean any = false;
        boolean allPass = true;
        boolean anyFail = false;
        boolean anyPartial = false;
        for (AssessmentResponse r : rows) {
            if (Boolean.TRUE.equals(r.getNotApplicable())) continue;
            String verdict = verdictOf(byId.get(r.getQuestionId()) == null ? null : byId.get(r.getQuestionId()).getResponseType(), r.getResponseValue());
            if (verdict == null) continue;
            any = true;
            if ("Failed".equals(verdict)) anyFail = true;
            else if ("Partial".equals(verdict)) anyPartial = true;
            if (!"Passed".equals(verdict)) allPass = false;
        }
        if (!any) return null;
        if (anyFail) return "NON_COMPLIANT";
        if (anyPartial) return "PARTIAL";
        return allPass ? "COMPLIANT" : "PARTIAL";
    }

    private Set<Long> acceptedInstanceIds(List<Long> instanceIds) {
        Set<Long> ids = new HashSet<>(instanceIds);
        Set<Long> accepted = new HashSet<>();
        for (AssessmentInstance inst : instances.findAllById(ids)) {
            if (ACCEPTED.contains(inst.getStatus())) accepted.add(inst.getInstanceId());
        }
        return accepted;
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
