package com.atheris.compliance.tenant.backend.modules.controls.service;

import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import com.atheris.compliance.tenant.backend.shared.util.NotificationConstants;
import com.atheris.compliance.tenant.backend.shared.util.ControlSchedule;
import com.atheris.compliance.tenant.backend.shared.util.WorkflowStatus;
import com.atheris.compliance.tenant.backend.modules.controls.dto.RecordTestRequest;
import com.atheris.compliance.tenant.backend.modules.controls.entity.*;
import com.atheris.compliance.tenant.backend.modules.controls.repository.*;
import com.atheris.compliance.tenant.backend.modules.findings.service.FindingService;
import com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationService;
import com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationTemplateService;
import com.atheris.compliance.tenant.backend.modules.org.entity.Owner;
import com.atheris.compliance.tenant.backend.modules.org.repository.OwnerRepository;
import com.atheris.compliance.tenant.backend.modules.settings.service.ComplianceSettingsService;
import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.dashboard.service.DashboardService;
import com.atheris.compliance.tenant.backend.modules.evidence.service.EvidenceVaultService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.email.EmailService;
import com.atheris.compliance.tenant.backend.shared.util.EscalationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class ControlTestService {

    private final ControlTestResultRepository testRepo;
    private final ControlTaskRepository taskRepo;
    private final ControlRepository controls;
    private final FindingService findingService;
    private final AuditService audit;
    private final NotificationService notifications;
    private final NotificationTemplateService templates;
    private final ControlTestDetails details;
    private final OwnerRepository ownerRepo;
    private final UserRepository userRepo;
    private final EmailService email;
    private final EvidenceVaultService evidenceVault;
    private final ComplianceSettingsService complianceSettings;
    private final com.atheris.compliance.tenant.backend.modules.users.service.ScopeService scopeService;
    private final DashboardService dashboardService;

    @Autowired @Lazy
    private ControlTestLinkService testLinks;

    public List<ControlTestResult> getTestHistory(Integer controlId) {
        return testRepo.findByControlIdOrderByTestDateDesc(controlId);
    }

    public ControlTestResult getTest(Long testId) {
        return testRepo.findById(testId)
            .orElseThrow(() -> ApiException.notFound("Control test not found: " + testId));
    }

    public List<ControlTestResult> getPendingReview() {
        return testRepo.findByReviewStatus(WorkflowStatus.REVIEW_PENDING);
    }

    public List<ControlTask> getTasksForUser(Integer userId) {
        return taskRepo.findByAssignedToUserIdAndStatusIn(userId,
            List.of(WorkflowStatus.TASK_PENDING, WorkflowStatus.TASK_IN_PROGRESS, WorkflowStatus.TASK_OVERDUE));
    }

    public List<ControlTask> getAllOverdue() {
        return taskRepo.findByStatusAndDueDateBefore(WorkflowStatus.TASK_PENDING, LocalDate.now());
    }

    public List<ControlTask> getTasksForControl(Integer controlId) {
        return taskRepo.findByControlId(controlId).stream()
            .filter(t -> !WorkflowStatus.TASK_COMPLETED.equals(t.getStatus()))
            .toList();
    }

    @Transactional
    public ControlTestResult recordTest(Integer controlId, RecordTestRequest req, User tester) {
        return record(controlId, req, tester.getUserId(), tester.getFullName(),
            !complianceSettings.requireControlTestReview());
    }

    @Transactional
    public ControlTestResult recordTestFromLink(Integer controlId, RecordTestRequest req, String testerName) {
        return record(controlId, req, null, testerName, false);
    }

    @Transactional
    public ControlTestResult recordTest(Integer controlId, RecordTestRequest req, List<MultipartFile> files, User tester) {
        List<MultipartFile> uploads = files == null ? List.of()
            : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (uploads.isEmpty()) {
            throw ApiException.conflict("evidence_required",
                "Attach supporting evidence before recording the test result.");
        }
        ControlTestResult result = record(controlId, req, tester.getUserId(), tester.getFullName(),
            !complianceSettings.requireControlTestReview());
        for (MultipartFile file : uploads) storeTestEvidence(file, result, req.getEvidenceName(), tester.getUserId());
        return result;
    }

    private void storeTestEvidence(MultipartFile file, ControlTestResult result, String evidenceName, Integer userId) {
        try {
            evidenceVault.upload(file, ControlTestLinkService.EVIDENCE_TYPE, result.getTestId(),
                evidenceName == null || evidenceName.isBlank() ? "Test evidence " + result.getTestDate() : evidenceName.trim(), userId);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to store the test evidence", e);
        }
    }

    private ControlTestResult record(Integer controlId, RecordTestRequest req, Integer testerUserId, String testerName,
                                     boolean autoAccept) {
        Control control = controls.findById(controlId)
            .orElseThrow(() -> ApiException.notFound("Control not found: " + controlId));
        scopeService.requireInScope(testerUserId, control.getControlOwnerDepartmentId(), control.getControlOwnerTeamId());
        ControlTestResult result = ControlTestResult.builder()
            .controlId(controlId)
            .testDate(req.getTestDate())
            .testedByUserId(testerUserId)
            .testedByName(testerName)
            .result(req.getResult())
            .resultDescription(req.getResultDescription())
            .failureSeverity(req.getFailureSeverity())
            .remediationRequired(req.getRemediationRequired())
            .remediationOwnerUserId(req.getRemediationOwnerUserId())
            .remediationOwnerId(req.getRemediationOwnerId())
            .remediationDeadline(req.getRemediationDeadline())
            .reviewStatus(autoAccept ? WorkflowStatus.REVIEW_ACCEPTED : WorkflowStatus.REVIEW_PENDING)
            .build();
        testRepo.save(result);

        if (autoAccept) {
            result.setReviewedByUserId(testerUserId);
            result.setReviewedByName(testerName);
            result.setReviewedAt(Instant.now());
            testRepo.save(result);
            applyAcceptedEffects(result);
            dashboardService.refreshTodayAfterCommit();
        } else {
            notifyReviewers(control, result, testerName, testerUserId);
        }

        audit.log(testerUserId, "control_test_recorded", "control", controlId.longValue(),
            Map.of("result", req.getResult(),
                   "reviewStatus", autoAccept ? WorkflowStatus.REVIEW_ACCEPTED : WorkflowStatus.REVIEW_PENDING));
        return result;
    }

    private void notifyReviewers(Control control, ControlTestResult result, String testerName, Integer testerUserId) {
        ControlTask openTask = currentOpenTask(control.getControlId());
        String reviewSummary = "Control test (" + result.getResult().toLowerCase() + ") on " + safeName(control)
            + " by " + (testerName == null ? "the responsible person" : testerName) + " is waiting for your review";
        Map<String, String> reviewVars = details.messageVars(control, openTask, testerName);
        details.putResult(reviewVars, result.getResult(), null);
        NotificationTemplateService.RenderedEmail review = templates.render(
            EscalationConstants.KEY_CONTROL_DATA_REVIEW, reviewVars);
        String reviewSubject = review.subject() != null ? review.subject()
            : "Review needed: control test " + shortRef(control);
        String reviewBody = review.body() != null ? review.body() : reviewSummary;
        String reviewLink = "/controls/tests/" + result.getTestId() + "/review";
        List<String> reviewCc = ownerCc(control);
        for (String role : List.of(AppRole.ANALYST, AppRole.CCO, AppRole.TENANT_ADMIN)) {
            notifications.notifyRoleEmailed(role, NotificationConstants.CATEGORY_CONTROLS, NotificationConstants.SEVERITY_MEDIUM,
                reviewSummary, reviewLink, reviewSubject, reviewBody, reviewCc, testerUserId);
        }
    }

    private ControlTask currentOpenTask(Integer controlId) {
        return taskRepo.findByControlId(controlId).stream()
            .filter(t -> WorkflowStatus.TASK_PENDING.equals(t.getStatus())
                      || WorkflowStatus.TASK_IN_PROGRESS.equals(t.getStatus())
                      || WorkflowStatus.TASK_OVERDUE.equals(t.getStatus()))
            .findFirst().orElse(null);
    }

    private String testerEmail(Control c) {
        if (c.getTesterUserId() != null) {
            String byUser = userRepo.findById(c.getTesterUserId()).map(User::getEmail)
                .filter(e -> e != null && !e.isBlank()).orElse(null);
            if (byUser != null) return byUser;
        }
        if (c.getTesterOwnerId() != null) {
            return ownerRepo.findById(c.getTesterOwnerId()).map(Owner::getEmail)
                .filter(e -> e != null && !e.isBlank()).orElse(null);
        }
        return null;
    }

    private List<String> ownerCc(Control control) {
        List<String> cc = new ArrayList<>();
        if (control.getControlOwnerId() != null) {
            ownerRepo.findById(control.getControlOwnerId())
                .map(Owner::getEmail)
                .filter(e -> e != null && !e.isBlank())
                .ifPresent(cc::add);
        }
        String team = complianceSettings.complianceTeamEmail();
        if (team != null && !team.isBlank() && !cc.contains(team)) cc.add(team);
        return cc;
    }

    @Transactional
    public ControlTestResult reviewTest(Long testId, String decision, String notes, User reviewer) {
        ControlTestResult t = testRepo.findById(testId)
            .orElseThrow(() -> ApiException.notFound("Control test not found: " + testId));
        if (!WorkflowStatus.REVIEW_ACCEPTED.equals(decision) && !WorkflowStatus.REVIEW_REJECTED.equals(decision)) {
            throw ApiException.badRequest("Decision must be " + WorkflowStatus.REVIEW_ACCEPTED
                + " or " + WorkflowStatus.REVIEW_REJECTED);
        }
        if (!AppRole.ANALYST.equals(reviewer.getRole())
                && t.getTestedByUserId() != null && t.getTestedByUserId().equals(reviewer.getUserId())) {
            throw ApiException.conflict("self_review",
                "You cannot review a control test you recorded yourself");
        }
        t.setReviewedByUserId(reviewer.getUserId());
        t.setReviewedByName(reviewer.getFullName());
        t.setReviewStatus(decision);
        t.setReviewNotes(notes);
        t.setReviewedAt(Instant.now());

        if (WorkflowStatus.REVIEW_ACCEPTED.equals(decision)) {
            applyAcceptedEffects(t);
            dashboardService.refreshTodayAfterCommit();
        } else {
            ensureOpenTask(t.getControlId());
        }
        ControlTestResult saved = testRepo.save(t);
        notifyTesterOutcome(saved, decision, notes);
        audit.log(reviewer.getUserId(), "test_reviewed", "control", t.getControlId().longValue(),
            Map.of("testId", testId, "decision", decision));
        return saved;
    }

    private void applyAcceptedEffects(ControlTestResult t) {
        Control control = controls.findById(t.getControlId()).orElse(null);
        if (control == null) return;
        boolean failed = WorkflowStatus.TEST_FAILED.equals(t.getResult())
                      || WorkflowStatus.TEST_PARTIAL.equals(t.getResult());
        if (failed) findingService.autoRaiseFromTest(t, control);
        taskRepo.findByControlId(control.getControlId()).stream()
            .filter(task -> WorkflowStatus.TASK_PENDING.equals(task.getStatus())
                         || WorkflowStatus.TASK_IN_PROGRESS.equals(task.getStatus())
                         || WorkflowStatus.TASK_OVERDUE.equals(task.getStatus()))
            .forEach(task -> {
                task.setStatus(WorkflowStatus.TASK_COMPLETED);
                task.setCompletedByTestId(t.getTestId());
                taskRepo.save(task);
            });
        scheduleNextTest(control);
    }

    private void ensureOpenTask(Integer controlId) {
        boolean openTaskExists = taskRepo.findByControlId(controlId).stream()
            .anyMatch(task -> !WorkflowStatus.TASK_COMPLETED.equals(task.getStatus()));
        if (openTaskExists) return;
        controls.findById(controlId).ifPresent(c -> taskRepo.save(ControlTask.builder()
            .controlId(c.getControlId())
            .controlNumber(c.getControlNumber())
            .controlName(c.getName())
            .taskType(WorkflowStatus.TASK_TYPE_SCHEDULED_TEST)
            .assignedToUserId(c.getTesterUserId())
            .assignedToName(c.getTesterName())
            .dueDate(LocalDate.now().plusDays(3))
            .status(WorkflowStatus.TASK_PENDING)
            .escalationLevel(0)
            .build()));
    }

    private void notifyTesterOutcome(ControlTestResult t, String decision, String notes) {
        Control control = controls.findById(t.getControlId()).orElse(null);
        if (control == null) return;
        String to = testerEmail(control);
        if (to == null || to.isBlank()) return;
        Map<String, String> vars = details.messageVars(control, currentOpenTask(control.getControlId()), control.getTesterName());
        details.putResult(vars, t.getResult(), notes);
        String key = WorkflowStatus.REVIEW_ACCEPTED.equals(decision)
            ? EscalationConstants.KEY_CONTROL_TEST_ACCEPTED
            : EscalationConstants.KEY_CONTROL_CHANGES_REQUESTED;
        NotificationTemplateService.RenderedEmail rendered = templates.render(key, vars);
        if (rendered.subject() == null || rendered.body() == null) return;
        String link = WorkflowStatus.REVIEW_ACCEPTED.equals(decision) ? null : testerTestLink(control, to);
        email.send(to, ownerCc(control), rendered.subject(), rendered.body(), link);
    }

    private String testerTestLink(Control control, String testerEmail) {
        ControlTask open = currentOpenTask(control.getControlId());
        String raw = testLinks.createTestLink(control.getControlId(),
            open == null ? null : open.getTaskId(), testerEmail, control.getTesterName(), null);
        return testLinks.uploadUrl(raw);
    }

    @Transactional
    public void reassignOpenTasks(Control control) {
        List<ControlTask> open = taskRepo.findByControlId(control.getControlId()).stream()
            .filter(t -> WorkflowStatus.TASK_PENDING.equals(t.getStatus())
                      || WorkflowStatus.TASK_IN_PROGRESS.equals(t.getStatus())
                      || WorkflowStatus.TASK_OVERDUE.equals(t.getStatus()))
            .toList();
        if (open.isEmpty()) return;
        LocalDate dueDate = openTaskDueDate(control);
        for (ControlTask t : open) {
            t.setAssignedToUserId(control.getTesterUserId());
            t.setAssignedToName(control.getTesterName());
            if (dueDate != null && !dueDate.equals(t.getDueDate())) {
                t.setDueDate(dueDate);
                if (WorkflowStatus.TASK_OVERDUE.equals(t.getStatus()) && dueDate.isAfter(LocalDate.now())) {
                    t.setStatus(WorkflowStatus.TASK_PENDING);
                }
            }
        }
        taskRepo.saveAll(open);
    }

    private LocalDate openTaskDueDate(Control control) {
        if (control.getFirstDueDate() != null) return control.getFirstDueDate();
        Integer days = ControlSchedule.daysForFrequency(control.getTestFrequency());
        return days == null ? null : LocalDate.now().plus(days, ChronoUnit.DAYS);
    }

    @Transactional
    public void scheduleNextTest(Control control) {
        if (control.getStatus() != null && !"Active".equalsIgnoreCase(control.getStatus())) {
            return;
        }
        boolean firstTest = taskRepo.findByControlId(control.getControlId()).isEmpty();
        if (firstTest && control.getFirstDueDate() != null) {
            taskRepo.save(buildTask(control, control.getFirstDueDate()));
            return;
        }
        Integer days = ControlSchedule.daysForFrequency(control.getTestFrequency());
        if (days == null) {
            return;
        }
        taskRepo.save(buildTask(control, LocalDate.now().plus(days, ChronoUnit.DAYS)));
    }

    @Transactional
    public void notifyNewTestTask(Integer controlId, Integer actorUserId) {
        if (controlId == null) return;
        Control control = controls.findById(controlId).orElse(null);
        if (control == null) return;
        String to = testerEmail(control);
        if (to == null || to.isBlank()) return;
        String actorEmail = actorUserId == null ? null : userRepo.findById(actorUserId).map(User::getEmail).orElse(null);
        if (actorEmail != null && actorEmail.equalsIgnoreCase(to)) return;
        try {
            ControlTask open = currentOpenTask(control.getControlId());
            String raw = testLinks.createTestLink(control.getControlId(),
                open == null ? null : open.getTaskId(), to, control.getTesterName(), actorUserId);
            List<String> cc = ownerCc(control);
            testLinks.sendTestRequest(control, open, to, cc, control.getTesterName(), raw);
        } catch (Throwable e) {
            log.warn("Control test request mail failed for control {}: {}", control.getControlId(), e.getMessage());
        }
    }

    private ControlTask buildTask(Control control, LocalDate dueDate) {
        return ControlTask.builder()
            .controlId(control.getControlId())
            .controlNumber(control.getControlNumber())
            .controlName(control.getName())
            .taskType(WorkflowStatus.TASK_TYPE_SCHEDULED_TEST)
            .assignedToUserId(control.getTesterUserId())
            .assignedToName(control.getTesterName())
            .dueDate(dueDate)
            .status(WorkflowStatus.TASK_PENDING)
            .escalationLevel(0)
            .build();
    }

    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void processOverdueTasks() {
        LocalDate today = LocalDate.now();
        List<ControlTask> due = taskRepo.findByStatusAndDueDateBefore(WorkflowStatus.TASK_PENDING, today);
        for (ControlTask t : due) {
            t.setStatus(WorkflowStatus.TASK_OVERDUE);
            taskRepo.save(t);
        }
        log.info("Marked {} control tasks as overdue", due.size());
    }

    private static String safeName(Control c) {
        return c.getName() != null && !c.getName().isBlank() ? c.getName() : "Control " + c.getControlId();
    }

    private static String shortRef(Control c) {
        return c.getControlNumber() != null && !c.getControlNumber().isBlank()
            ? c.getControlNumber() : "Control " + c.getControlId();
    }
}