package com.atheris.compliance.tenant.backend.modules.obligations.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data @Builder
public class ObligationRegisterItem {
    private Long obligationId;
    private String name;
    private String title;
    private Integer obligationNumber;
    private String description;
    private String plainEnglishStatement;
    private String sectionReference;
    private String areaOfFocus;
    private String obligationType;
    private String recurringDeadlineType;
    private String riskDescription;
    private LocalDate effectiveDate;
    private String actName;
    private Long regulationId;

    private Long instrumentId;
    private String sourceTitle;
    private String regulatorAbbreviation;
    private String regulatorName;
    private Long tenantRegulatorId;

    private String applicability;
    private String tenantRiskRating;
    /** Alias of {@link #tenantRiskRating} so the register can bind the shared intel column set. */
    private String riskRating;
    private String inherentRiskRating;
    private String inherentLikelihood;
    private String inherentImpact;
    private String residualRiskRating;
    private String residualLikelihood;
    /** Classification impact/likelihood — the axes the dashboard risk heatmap plots. */
    private String impactRating;
    private String likelihoodRating;
    private String assignedOwnerName;
    /** Org owner actually assigned (null when the name is only the seeded "responsible party" text). */
    private Integer assignedOwnerId;
    private Integer assignedOwnerUserId;
    private String controlOwner;
    private String assignedDepartment;
    private String status;
    private boolean active;
    private List<Integer> linkedControlIds;
    private Integer controlCount;
    private Integer requirementCount;
    private Integer coveredRequirementCount;
    private Integer gapRequirementCount;
    private String complianceState;
    private Boolean hasGap;
    private Integer activeFindingsCount;
    private Long latestActiveFindingId;
    private List<Long> linkedReturnIds;
    private List<String> returnNames;
    private Integer classificationVersion;
    private Instant classifiedAt;
    private List<SanctionItem> sanctions;

    @Data @Builder
    public static class SanctionItem {
        private String sanctionType;
        private BigDecimal sanctionAmountNaira;
        private Boolean sanctionAmountPerDay;
        private List<String> liableRoles;
        private Integer severityScore;
        private Boolean hasBeenEnforced;
        private String description;
        private String sourceSectionReference;
        private String riskExplanation;
        private String penaltyDetails;
        private Long regulationId;
        private String actName;
    }
}
