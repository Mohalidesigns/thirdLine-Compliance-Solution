package com.atheris.compliance.tenant.backend.modules.assessments.service;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentResponseDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@Service
public class AssessmentScoringService {

    public static final String COMPLIANT = "COMPLIANT";
    public static final String PARTIAL = "PARTIALLY_COMPLIANT";
    public static final String NON_COMPLIANT = "NON_COMPLIANT";
    public static final String NOT_ASSESSED = "NOT_ASSESSED";

    public Result evaluate(List<AssessmentResponseDto> responses, Map<String, Object> scoring) {
        int compliant = intOf(scoring, "compliant", 85);
        int partial = intOf(scoring, "partial", 60);
        int nonCompliant = intOf(scoring, "nonCompliant", 40);

        double weightedSum = 0;
        double weightTotal = 0;
        boolean anyMandatoryFail = false;
        boolean anyAnswered = false;
        boolean anyMandatoryMissingEvidence = false;

        for (AssessmentResponseDto r : responses) {
            if (Boolean.TRUE.equals(r.getNotApplicable())) continue;
            int weight = r.getIsMandatory() == null || r.getIsMandatory() ? 1 : 0;
            if (weight == 0) weight = 1;
            boolean answered = r.getResponseValue() != null && !r.getResponseValue().isBlank();
            Integer score = scoreOfValue(r.getResponseType(), r.getResponseValue());
            if (!answered) {
                if (Boolean.TRUE.equals(r.getIsMandatory())) anyMandatoryFail = true;
                weightTotal += weight;
                continue;
            }
            anyAnswered = true;
            if (score == null) {
                continue;
            }
            weightedSum += score * weight;
            weightTotal += weight;
            if (score == 0 && Boolean.TRUE.equals(r.getIsMandatory())) anyMandatoryFail = true;
        }

        double pct = weightTotal == 0 ? 0 : weightedSum / weightTotal;
        BigDecimal score = BigDecimal.valueOf(pct).setScale(2, RoundingMode.HALF_UP);

        String status;
        if (!anyAnswered) {
            status = NOT_ASSESSED;
        } else if (anyMandatoryFail || pct < nonCompliant) {
            status = NON_COMPLIANT;
        } else if (anyMandatoryMissingEvidence) {
            status = PARTIAL;
        } else if (pct >= compliant) {
            status = COMPLIANT;
        } else if (pct >= partial) {
            status = PARTIAL;
        } else {
            status = NON_COMPLIANT;
        }
        return new Result(score, status);
    }

    public static Integer scoreOfValue(String responseType, String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        return switch (responseType == null ? "" : responseType) {
            case "YES_NO" -> v.equalsIgnoreCase("yes") || v.equalsIgnoreCase("true") || v.equalsIgnoreCase("passed") ? 100 : 0;
            case "YES_NO_PARTIAL" -> {
                if (v.equalsIgnoreCase("yes")) yield 100;
                if (v.equalsIgnoreCase("partially") || v.equalsIgnoreCase("partial")) yield 50;
                yield 0;
            }
            case "NUMERIC" -> {
                try { yield (int) Math.max(0, Math.min(100, Double.parseDouble(v))); }
                catch (NumberFormatException e) { yield null; }
            }
            default -> null;
        };
    }

    private static int intOf(Map<String, Object> scoring, String key, int dflt) {
        if (scoring == null || scoring.get(key) == null) return dflt;
        Object v = scoring.get(key);
        if (v instanceof Number n) return n.intValue();
        try { return Integer.parseInt(v.toString()); } catch (NumberFormatException e) { return dflt; }
    }

    public record Result(BigDecimal score, String complianceStatus) {}
}
