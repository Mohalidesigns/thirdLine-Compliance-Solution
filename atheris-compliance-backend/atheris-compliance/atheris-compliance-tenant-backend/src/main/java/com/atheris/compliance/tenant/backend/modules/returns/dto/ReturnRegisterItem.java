package com.atheris.compliance.tenant.backend.modules.returns.dto;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDate;
import java.util.List;

@Data @Builder
public class ReturnRegisterItem {
    private Long returnId;
    private String returnName;
    /** Alias of {@link #returnName} for the shared intel return column. */
    private String title;
    /** The governing act's platform regulation id (see {@code regulatory_returns.act_id}). */
    private Long actId;
    private String actName;
    /** Data-quality signal: how many obligations this return is linked to (0 = none). */
    private Integer linkedObligationCount;
    /** Fallback for the Act/Obligation column when the return has no act: the first linked obligation's title. */
    private String linkedObligationTitle;
    private String filingRegulator;
    private String frequency;
    private String frequencyType;
    /** Alias shown in the shared "Deadline" column: the regulator's wording, else the current due date. */
    private String deadline;
    private String responsibleUnit;
    private String responsiblePerson;
    private List<String> responsibleUnits;
    private List<String> responsiblePersons;
    private String returnOwnerName;
    private String returnOwnerEmail;
    private String filingChannel;
    private Long escalationPolicyId;
    private String currentPeriod;
    private LocalDate currentDueDate;
    private LocalDate currentExternalDueDate;
    private boolean active;
    private String currentStatus;
    private String currentStage;
    private Long currentInstanceId;
    private List<ProjectedPeriod> projectedInstances;
    private int totalInstances;
    private int overdueCount;
    private boolean hasOverdue;
    /** Monthly-or-longer return with no due rule: no periods are generated until a due date is set. */
    private boolean dueDateNeeded;
    /** {@code DATE} | {@code OFFSET} | null. */
    private String dueRuleType;
    /** The anchor when {@code dueRuleType} is DATE. */
    private LocalDate firstDueDate;
    /** Days after period end when {@code dueRuleType} is OFFSET. */
    private Integer daysAfterPeriodEnd;
    private Integer prepDays;
    /** The platform's deadline wording (hint for people setting a date). */
    private String deadlineText;
    /** {@code platform_text} | {@code user} | null. */
    private String dueDateSource;
    private boolean eventTriggerConfigured;
    private String eventTriggerLabel;
    private String eventDeadlineMode;
    private Integer eventDeadlineDays;
    private String eventDeadlineUnit;
    private int eventFilingCount;
    private long eventOverdueCount;

    @Data @Builder
    public static class ProjectedPeriod {
        private String period;
        private LocalDate dueDate;
    }
}
