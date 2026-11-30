package com.atheris.compliance.tenant.backend.modules.obligations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.time.LocalDate;
import java.util.List;

@Data
public class ObligationRequest {
    private Long instrumentId;
    @NotBlank private String name;
    private Long tenantRegulatorId;
    private String description;
    private String areaOfFocus;
    private String sectionReference;
    private String obligationType;
    private String recurringDeadlineType;
    private LocalDate effectiveDate;
    private String impactRating;
    private String likelihoodRating;
    private List<Integer> linkedControlIds;
    private List<String> obligationTexts;
    private String changeReason;
    private Boolean active;
}