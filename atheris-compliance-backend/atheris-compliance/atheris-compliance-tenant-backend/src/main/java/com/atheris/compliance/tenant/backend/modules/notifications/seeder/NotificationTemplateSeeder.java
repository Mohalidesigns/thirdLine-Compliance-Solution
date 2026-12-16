package com.atheris.compliance.tenant.backend.modules.notifications.seeder;

import com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationTemplateService;
import com.atheris.compliance.tenant.backend.shared.util.EscalationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@Order(21)
public class NotificationTemplateSeeder implements ApplicationRunner {

    private final NotificationTemplateService templates;

    private static final String ESCALATION_DETAILS = "Act/Obligation: {{actObligation}}\n"
        + "Regulator: {{regulator}}\n"
        + "Responsible person: {{responsiblePerson}}";

    private static final String CONTROL_DETAILS_PREV = "Control: {{controlName}} ({{controlNumber}})\n"
        + "Act/Regulation: {{actName}}\n"
        + "Control owner: {{ownerName}}\n"
        + "Department: {{department}}\n"
        + "Tester: {{responsiblePerson}}\n"
        + "Test frequency: {{testFrequency}}\n"
        + "Due date: {{dueDate}}";

    private static final String CONTROL_DETAILS = "Control: {{controlName}} ({{controlNumber}})\n"
        + "Control owner: {{ownerName}}\n"
        + "Tester: {{responsiblePerson}}\n"
        + "Test frequency: {{testFrequency}}\n"
        + "Due date: {{dueDate}}";

    private static final String FINDING_DETAILS_OLD = "Finding: #{{findingId}} ({{severity}})\n"
        + "Type: {{findingType}}\n"
        + "Details: {{findingDescription}}\n"
        + "Control: {{controlName}} ({{controlNumber}})\n"
        + "Act/Regulation: {{actName}}\n"
        + "Control owner: {{controlOwner}}\n"
        + "Department: {{department}}\n"
        + "Obligation: {{obligation}}\n"
        + "Triggered by: control test on {{testDate}} (result {{testResult}})\n"
        + "Remediation owner: {{responsiblePerson}}\n"
        + "Remediation deadline: {{remediationDeadline}}\n"
        + "Status: {{findingStatus}}";

    private static final String FINDING_DETAILS = "Type: {{findingType}}\n"
        + "Details: {{findingDescription}}\n"
        + "Control: {{controlName}} ({{controlNumber}})\n"
        + "Control owner: {{controlOwner}}\n"
        + "Department: {{department}}\n"
        + "Triggered by: control test on {{testDate}} (result {{testResult}})\n"
        + "Remediation owner: {{responsiblePerson}}\n"
        + "Remediation deadline: {{remediationDeadline}}\n"
        + "Status: {{findingStatus}}";

    private static final String FILING_DETAILS = "{{returnName}}\n"
        + "Act/Obligation: {{actObligation}}\n"
        + "Regulator: {{regulator}}\n"
        + "Responsible person: {{responsiblePerson}}\n"
        + "Due date: {{dueDate}}\n"
        + "Period: {{period}}\n";

    private static final String ASSESSMENT_DETAILS = "Assessment: {{assessmentName}}\n"
        + "Template: {{templateName}}\n"
        + "Department: {{department}}\n"
        + "Respondent: {{responsiblePerson}}\n"
        + "Due date: {{dueDate}}";

    @Override
    public void run(ApplicationArguments args) {
        try {
            templates.ensure(EscalationConstants.KEY_RETURN_APPROACHING,
                "Upcoming filing: {{returnName}}",
                "Hi {{recipientName}},\n\n{{returnName}} ({{period}}) is due on {{dueDate}}, {{daysLeft}} day(s) away "
                    + "— please prepare and submit the filing.\n\n" + ESCALATION_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_RETURN_FILING_REQUEST,
                "Action required: filing data for {{returnName}}",
                "Hi {{recipientName}},\n\n{{returnName}} ({{period}}) is due on {{dueDate}}{{timing}} "
                    + "— please prepare and submit the filing.\n\n" + ESCALATION_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_RETURN_REMINDER,
                "Reminder: {{returnName}} due {{dueDate}}",
                "Hi {{recipientName}},\n\nThis is a reminder that {{returnName}} ({{period}}) is still due on {{dueDate}} "
                    + "({{daysLeft}} day(s) left) — please submit to avoid escalation.\n\n" + ESCALATION_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_RETURN_DUE_TODAY,
                "Due today: {{returnName}}",
                "Hi {{recipientName}},\n\n{{returnName}} ({{period}}) is due today ({{dueDate}}) "
                    + "— please submit it now to avoid escalation.\n\n" + ESCALATION_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_RETURN_OVERDUE,
                "[L{{level}}] Overdue filing: {{returnName}}",
                "{{returnName}} ({{period}}) was due on {{dueDate}} and is {{daysLate}} day(s) overdue.\n\n"
                    + ESCALATION_DETAILS + "\nEscalated to level {{level}}.", true);
            templates.upgrade(EscalationConstants.KEY_CONTROL_APPROACHING,
                "Hi {{recipientName}},\n\nA test of control \"{{controlName}}\" is due on {{dueDate}} "
                    + "({{daysLeft}} day(s) left) — please perform the test.\n\n" + CONTROL_DETAILS_PREV,
                "Upcoming control test: {{controlName}}",
                "Hi {{recipientName}},\n\nA test of control \"{{controlName}}\" is due on {{dueDate}} "
                    + "({{daysLeft}} day(s) left) — please perform the test.\n\n" + CONTROL_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_CONTROL_DUE_TODAY,
                "Due today: control test {{controlName}}",
                "Hi {{recipientName}},\n\nA test of control \"{{controlName}}\" is due today ({{dueDate}}) "
                    + "— please perform the test.\n\n" + CONTROL_DETAILS, true);
            templates.upgrade(EscalationConstants.KEY_CONTROL_REMINDER,
                "Hi {{recipientName}},\n\nThis is a reminder that the test of control \"{{controlName}}\" is still "
                    + "due on {{dueDate}} ({{daysLeft}} day(s) left) — please record the result.\n\n" + CONTROL_DETAILS_PREV,
                "Reminder: test control {{controlName}}",
                "Hi {{recipientName}},\n\nThis is a reminder that the test of control \"{{controlName}}\" is still "
                    + "due on {{dueDate}} ({{daysLeft}} day(s) left) — please record the result.\n\n" + CONTROL_DETAILS, true);
            templates.upgrade(EscalationConstants.KEY_CONTROL_REQUEST,
                "Hi {{recipientName}},\n\nPlease perform the test of control \"{{controlName}}\" and record the "
                    + "result using the link below.\n\n" + CONTROL_DETAILS_PREV,
                "Action required: test control {{controlName}}",
                "Hi {{recipientName}},\n\nPlease perform the test of control \"{{controlName}}\" and record the "
                    + "result using the link below.\n\n" + CONTROL_DETAILS, true);
            templates.upgrade(EscalationConstants.KEY_CONTROL_OVERDUE,
                "The test of control \"{{controlName}}\" was due on {{dueDate}} and is {{daysLate}} day(s) overdue.\n\n"
                    + CONTROL_DETAILS_PREV + "\n\nEscalated to level {{level}}.",
                "[L{{level}}] Overdue control test: {{controlName}}",
                "The test of control \"{{controlName}}\" was due on {{dueDate}} and is {{daysLate}} day(s) overdue.\n\n"
                    + CONTROL_DETAILS + "\n\nEscalated to level {{level}}.", true);
            templates.upgrade(EscalationConstants.KEY_CONTROL_DATA_REVIEW,
                CONTROL_DETAILS_PREV + "\n\nA test result ({{result}}) was submitted by {{responsiblePerson}} and is waiting "
                    + "for your review.",
                "Control test submitted: {{controlName}}",
                CONTROL_DETAILS + "\n\nA test result ({{result}}) was submitted by {{responsiblePerson}} and is waiting "
                    + "for your review.", false);
            templates.upgrade(EscalationConstants.KEY_CONTROL_DATA_RECEIPT,
                CONTROL_DETAILS_PREV + "\n\nYour test result has been recorded and is being reviewed.",
                "Received: {{controlName}} test result",
                CONTROL_DETAILS + "\n\nYour test result has been recorded and is being reviewed.", false);
            templates.upgrade(EscalationConstants.KEY_CONTROL_TEST_ACCEPTED,
                CONTROL_DETAILS_PREV + "\n\nYour test result ({{result}}) has been reviewed and accepted. Thank you.",
                "Accepted: {{controlName}} test result",
                CONTROL_DETAILS + "\n\nYour test result ({{result}}) has been reviewed and accepted. Thank you.", false);
            templates.upgrade(EscalationConstants.KEY_CONTROL_CHANGES_REQUESTED,
                CONTROL_DETAILS_PREV + "\n\n{{reviewNotes}}\n\nPlease review and record the test again using the link below.",
                "Changes requested: {{controlName}} test",
                CONTROL_DETAILS + "\n\n{{reviewNotes}}\n\nPlease review and record the test again using the link below.", false);
            templates.upgrade(EscalationConstants.KEY_FINDING_RAISED,
                "Hi {{recipientName}},\n\nFinding #{{findingId}} ({{severity}}) needs remediation. Please provide the "
                    + "remediation evidence using the link below.\n\n" + FINDING_DETAILS_OLD,
                "Action required: Finding raised against control {{controlName}}",
                "Hi {{recipientName}},\n\nControl {{controlName}} needs remediation. Kindly remediate and provide "
                    + "evidence using the link below.\n\n" + FINDING_DETAILS, true);
            templates.upgrade(EscalationConstants.KEY_FINDING_APPROACHING,
                "Hi {{recipientName}},\n\nThe remediation for finding #{{findingId}} is due on {{remediationDeadline}} "
                    + "({{daysLeft}} day(s) left). Please submit the evidence using the link below.\n\n" + FINDING_DETAILS_OLD,
                "Upcoming remediation deadline: finding #{{findingId}}",
                "Hi {{recipientName}},\n\nThe remediation for finding #{{findingId}} is due on {{remediationDeadline}} "
                    + "({{daysLeft}} day(s) left). Please submit the evidence using the link below.\n\n" + FINDING_DETAILS, true);
            templates.upgrade(EscalationConstants.KEY_FINDING_REMINDER,
                "Hi {{recipientName}},\n\nThis is a reminder that the remediation for finding #{{findingId}} is still "
                    + "due on {{remediationDeadline}} ({{daysLeft}} day(s) left).\n\n" + FINDING_DETAILS_OLD,
                "Reminder: finding #{{findingId}} remediation due {{remediationDeadline}}",
                "Hi {{recipientName}},\n\nThis is a reminder that the remediation for finding #{{findingId}} is still "
                    + "due on {{remediationDeadline}} ({{daysLeft}} day(s) left).\n\n" + FINDING_DETAILS, true);
            templates.upgrade(EscalationConstants.KEY_FINDING_OVERDUE,
                "The remediation for finding #{{findingId}} was due on {{remediationDeadline}} and is {{daysLate}} "
                    + "day(s) overdue.\n\n" + FINDING_DETAILS_OLD + "\n\nEscalated to level {{level}}.",
                "[L{{level}}] Overdue finding remediation: #{{findingId}}",
                "The remediation for finding #{{findingId}} was due on {{remediationDeadline}} and is {{daysLate}} "
                    + "day(s) overdue.\n\n" + FINDING_DETAILS + "\n\nEscalated to level {{level}}.", true);
            templates.upgrade(EscalationConstants.KEY_FINDING_DATA_REVIEW,
                FINDING_DETAILS_OLD + "\n\nRemediation evidence was submitted by {{responsiblePerson}} and is waiting for "
                    + "your review.",
                "Remediation submitted: finding #{{findingId}}",
                FINDING_DETAILS + "\n\nRemediation evidence was submitted by {{responsiblePerson}} and is waiting for "
                    + "your review.", false);
            templates.upgrade(EscalationConstants.KEY_FINDING_RECEIPT,
                FINDING_DETAILS_OLD + "\n\nYour remediation has been received and is being reviewed.",
                "Received: finding #{{findingId}} remediation",
                FINDING_DETAILS + "\n\nYour remediation has been received and is being reviewed.", false);
            templates.upgrade(EscalationConstants.KEY_FINDING_CHANGES_REQUESTED,
                FINDING_DETAILS_OLD + "\n\n{{reviewNotes}}\n\nPlease review and submit the remediation again using the "
                    + "link below.",
                "Changes requested: finding #{{findingId}} remediation",
                FINDING_DETAILS + "\n\n{{reviewNotes}}\n\nPlease review and submit the remediation again using the "
                    + "link below.", false);
            templates.ensure(EscalationConstants.KEY_RETURN_REPORT_REVIEW,
                "Review required: {{returnName}}", FILING_DETAILS, false);
            templates.ensure(EscalationConstants.KEY_RETURN_DATA_REVIEW,
                "Filing data submitted: {{returnName}}", FILING_DETAILS, false);
            templates.ensure(EscalationConstants.KEY_RETURN_DATA_RECEIPT,
                "Received: {{returnName}} filing data",
                FILING_DETAILS + "\nYour submission has been received and is being reviewed.\n", false);
            templates.ensure(EscalationConstants.KEY_RETURN_CHANGES_REQUESTED,
                "Changes requested: {{returnName}}",
                FILING_DETAILS + "\nPlease review the requested changes and resubmit the draft.\n", false);
            templates.ensure(EscalationConstants.KEY_TASK_ASSIGNED,
                "Action required: {{obligationTitle}} needs a control",
                "Hi {{recipientName}},\n\nThe obligation \"{{obligationTitle}}\" has no covering control "
                    + "(risk: {{riskRating}}). Please review it and link a control to close the gap.\n\n"
                    + "Act/Regulation: {{actName}}\nArea of focus: {{areaOfFocus}}", false);
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_APPROACHING,
                "Upcoming control test: {{controlName}}", "Upcoming control test: {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_DUE_TODAY,
                "Due today: control test {{controlName}}", "Due today: control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_REMINDER,
                "Reminder: test control {{controlName}}", "Reminder: control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_REQUEST,
                "Action required: test control {{controlName}}", "Action required: control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_OVERDUE,
                "[L{{level}}] Overdue control test: {{controlName}}", "[L{{level}}] Overdue control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_DATA_REVIEW,
                "Control test submitted: {{controlName}}", "Control test submitted: {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_DATA_RECEIPT,
                "Received: {{controlName}} test result", "Received: control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_TEST_ACCEPTED,
                "Accepted: {{controlName}} test result", "Accepted: control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_CONTROL_CHANGES_REQUESTED,
                "Changes requested: {{controlName}} test", "Changes requested: control test {{controlNumber}}");
            templates.upgradeSubject(EscalationConstants.KEY_FINDING_RAISED,
                "Action required: Finding raised against control {{controlName}}",
                "Action required: finding #{{findingId}} remediation");
            templates.ensure(EscalationConstants.KEY_ASSESSMENT_APPROACHING,
                "Upcoming assessment: {{assessmentName}}",
                "Hi {{recipientName}},\n\nThe assessment \"{{assessmentName}}\" is due on {{dueDate}} "
                    + "({{daysLeft}} day(s) left) — please complete and submit your responses.\n\n" + ASSESSMENT_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_ASSESSMENT_DUE_TODAY,
                "Due today: assessment {{assessmentName}}",
                "Hi {{recipientName}},\n\nThe assessment \"{{assessmentName}}\" is due today ({{dueDate}}) "
                    + "— please submit it now to avoid escalation.\n\n" + ASSESSMENT_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_ASSESSMENT_REMINDER,
                "Reminder: assessment {{assessmentName}} due {{dueDate}}",
                "Hi {{recipientName}},\n\nThis is a reminder that the assessment \"{{assessmentName}}\" is still due on "
                    + "{{dueDate}} ({{daysLeft}} day(s) left) — please submit to avoid escalation.\n\n" + ASSESSMENT_DETAILS, true);
            templates.ensure(EscalationConstants.KEY_ASSESSMENT_OVERDUE,
                "[L{{level}}] Overdue assessment: {{assessmentName}}",
                "The assessment \"{{assessmentName}}\" was due on {{dueDate}} and is {{daysLate}} day(s) overdue.\n\n"
                    + ASSESSMENT_DETAILS + "\n\nEscalated to level {{level}}.", true);
            log.info("[TemplateSeeder] notification templates ensured");
        } catch (Throwable e) {
            log.error("[TemplateSeeder] failed: {}", e.getMessage(), e);
        }
    }
}
