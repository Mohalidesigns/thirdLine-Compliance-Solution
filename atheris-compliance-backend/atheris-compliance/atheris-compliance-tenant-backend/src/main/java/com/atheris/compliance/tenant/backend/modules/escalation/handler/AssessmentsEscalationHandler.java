package com.atheris.compliance.tenant.backend.modules.escalation.handler;

import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentCampaign;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentInstance;
import com.atheris.compliance.tenant.backend.modules.assessments.entity.AssessmentTemplate;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentCampaignRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentInstanceRepository;
import com.atheris.compliance.tenant.backend.modules.assessments.repository.AssessmentTemplateRepository;
import com.atheris.compliance.tenant.backend.modules.escalation.engine.EscalationCandidate;
import com.atheris.compliance.tenant.backend.modules.escalation.engine.EscalationSubjectHandler;
import com.atheris.compliance.tenant.backend.modules.escalation.engine.Person;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.util.EscalationConstants;
import com.atheris.compliance.tenant.backend.shared.util.NotificationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@Slf4j
@RequiredArgsConstructor
public class AssessmentsEscalationHandler implements EscalationSubjectHandler {

    private static final List<String> CLOSED = List.of("FINALISED", "CLOSED", "REJECTED");

    private final AssessmentInstanceRepository instances;
    private final AssessmentCampaignRepository campaigns;
    private final AssessmentTemplateRepository templates;
    private final UserRepository users;

    @Override
    public String subjectType() {
        return EscalationConstants.SUBJECT_ASSESSMENT;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationCandidate> findCandidates(LocalDate today) {
        List<AssessmentInstance> open = instances.findByStatusNotIn(CLOSED);
        if (open.isEmpty()) return List.of();
        Set<Long> campaignIds = new HashSet<>();
        for (AssessmentInstance i : open) if (i.getCampaignId() != null) campaignIds.add(i.getCampaignId());
        Map<Long, AssessmentCampaign> byId = new HashMap<>();
        for (AssessmentCampaign c : campaigns.findAllById(campaignIds)) byId.put(c.getCampaignId(), c);
        Set<Long> templateIds = new HashSet<>();
        for (AssessmentInstance i : open) if (i.getTemplateId() != null) templateIds.add(i.getTemplateId());
        Map<Long, String> templateNames = new HashMap<>();
        for (AssessmentTemplate t : templates.findAllById(templateIds)) templateNames.put(t.getTemplateId(), t.getName());

        LocalDate from = today.minusDays(150);
        LocalDate to = today.plusDays(150);
        List<EscalationCandidate> out = new ArrayList<>();
        for (AssessmentInstance i : open) {
            if (i.getRespondentUserId() == null) continue;
            AssessmentCampaign c = i.getCampaignId() == null ? null : byId.get(i.getCampaignId());
            if (c == null || c.getResponseDeadline() == null) continue;
            LocalDate due = c.getResponseDeadline();
            if (due.isBefore(from) || due.isAfter(to)) continue;
            Map<String, String> extra = new HashMap<>();
            extra.put("assessmentName", c.getName() == null ? "" : c.getName());
            extra.put("templateName", i.getTemplateId() == null ? "" : templateNames.getOrDefault(i.getTemplateId(), ""));
            extra.put("department", i.getDepartmentName() == null ? "" : i.getDepartmentName());
            extra.put("responsiblePerson", i.getRespondentName() == null ? "" : i.getRespondentName());
            out.add(new EscalationCandidate(
                EscalationConstants.SUBJECT_ASSESSMENT,
                i.getInstanceId(),
                label(i, c),
                null,
                assignees(i),
                owner(c),
                due.atStartOfDay(),
                null,
                i.getInstanceId(),
                "/assessments?tab=assessments&instanceId=",
                NotificationConstants.CATEGORY_ASSESSMENTS,
                extra,
                null,
                true, true,
                List.of(),
                i.getDepartmentId(),
                i.getTeamId()));
        }
        return out;
    }

    @Override
    public boolean remindUnstarted() {
        return true;
    }

    private List<Person> assignees(AssessmentInstance i) {
        if (i.getRespondentUserId() == null) return List.of();
        User u = users.findById(i.getRespondentUserId()).orElse(null);
        return List.of(u == null ? new Person(i.getRespondentName(), null, i.getRespondentUserId())
            : new Person(u.getFullName(), u.getEmail(), u.getUserId()));
    }

    private Person owner(AssessmentCampaign c) {
        if (c == null || c.getCreatedByUserId() == null) return null;
        return users.findById(c.getCreatedByUserId())
            .map(u -> new Person(u.getFullName(), u.getEmail(), u.getUserId()))
            .orElse(null);
    }

    private static String label(AssessmentInstance i, AssessmentCampaign c) {
        String name = c != null && c.getName() != null && !c.getName().isBlank() ? c.getName() : "Assessment";
        String ref = i.getReference();
        return ref == null || ref.isBlank() ? name : name + " (" + ref + ")";
    }
}
