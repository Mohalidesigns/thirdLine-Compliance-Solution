package com.atheris.compliance.tenant.backend.modules.obligations.service;

import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.controls.entity.Control;
import com.atheris.compliance.tenant.backend.modules.controls.entity.ControlTestResult;
import com.atheris.compliance.tenant.backend.modules.findings.entity.Finding;
import com.atheris.compliance.tenant.backend.modules.findings.repository.FindingRepository;
import com.atheris.compliance.tenant.backend.shared.util.WorkflowStatus;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlRepository;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlTestResultRepository;
import com.atheris.compliance.tenant.backend.modules.controls.service.ControlThemeService;
import com.atheris.compliance.tenant.backend.modules.controls.service.ControlEffectiveness;
import com.atheris.compliance.tenant.backend.modules.settings.service.ComplianceSettingsService;
import com.atheris.compliance.tenant.backend.modules.evidence.entity.EvidenceFile;
import com.atheris.compliance.tenant.backend.modules.evidence.repository.EvidenceFileRepository;
import com.atheris.compliance.tenant.backend.modules.obligations.dto.*;
import com.atheris.compliance.tenant.backend.modules.obligations.entity.*;
import com.atheris.compliance.tenant.backend.modules.obligations.repository.*;
import com.atheris.compliance.tenant.backend.modules.org.entity.Department;
import com.atheris.compliance.tenant.backend.modules.requirements.dto.RequirementSummary;
import com.atheris.compliance.tenant.backend.modules.requirements.service.ComplianceState;
import com.atheris.compliance.tenant.backend.modules.requirements.service.RequirementService;
import com.atheris.compliance.tenant.backend.modules.org.entity.Owner;
import com.atheris.compliance.tenant.backend.modules.org.repository.DepartmentRepository;
import com.atheris.compliance.tenant.backend.modules.org.repository.OwnerRepository;
import com.atheris.compliance.tenant.backend.modules.returns.entity.RegulatoryReturn;
import com.atheris.compliance.tenant.backend.modules.returns.repository.RegulatoryReturnRepository;
import com.atheris.compliance.tenant.backend.modules.subscriptions.entity.TenantRegulator;
import com.atheris.compliance.tenant.backend.modules.subscriptions.repository.TenantRegulatorRepository;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.platform.client.PlatformApiClient;
import com.atheris.compliance.tenant.backend.shared.platform.dto.PlatformInstrumentDetail;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service @Slf4j @RequiredArgsConstructor
public class ObligationService {

    private final ObligationClassificationRepository classifications;
    private final ClassificationHistoryRepository history;
    private final ObligationRepository obligationRepo;
    private final ControlRepository controlRepo;
    private final com.atheris.compliance.tenant.backend.modules.controls.service.ControlService controlService;
    private final RequirementService requirementService;
    private final RegulatoryReturnRepository returnRepo;
    private final EvidenceFileRepository evidenceRepo;
    private final UserRepository userRepo;
    private final AuditService audit;
    private final PlatformApiClient platform;
    private final OwnerRepository ownerRepo;
    private final DepartmentRepository departmentRepo;
    private final RegulatorySanctionRepository sanctionRepo;
    private final ObligationSanctionRepository obligationSanctionRepo;
    private final TenantRegulatorRepository tenantRegulatorRepo;
    private final FindingRepository findingRepo;
    private final ControlThemeService controlThemeService;
    private final ControlTestResultRepository controlTestResults;
    private final com.atheris.compliance.tenant.backend.modules.controls.repository.ControlTaskRepository controlTasks;
    private final ComplianceSettingsService complianceSettings;
    private final com.atheris.compliance.tenant.backend.shared.email.EmailService email;
    private final com.atheris.compliance.tenant.backend.modules.notifications.service.NotificationTemplateService templates;
    private final com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentComplianceSource assessmentSource;

    private static final List<String> RISK_LEVELS = List.of("Critical", "High", "Moderate", "Low");

    /** Control effectiveness: the latest accepted control test decides; a failed or partial assessment
     *  of a source covering the control downgrades a pass to PARTIAL. */
    private Map<Integer, String> complianceResults(Collection<Integer> controlIds) {
        if (controlIds == null || controlIds.isEmpty()) return Map.of();
        Map<Integer, String> latest = new java.util.HashMap<>(latestAcceptedResults(controlIds));
        Map<Integer, String> downgrades = assessmentSource.controlDowngrades(controlIds);
        for (Map.Entry<Integer, String> e : downgrades.entrySet()) {
            latest.put(e.getKey(), com.atheris.compliance.tenant.backend.modules.requirements.service.ComplianceState
                .blendWithAssessment(latest.get(e.getKey()), e.getValue()));
        }
        return latest;
    }

    private volatile List<ObligationRegisterItem> cachedRows;
    private volatile long cacheTimestamp;
    private static final long CACHE_TTL_MS = 5000;

    // ------------------------------------------------------------------ register

    public Page<ObligationRegisterItem> getRegisterList(
            String q, String risk, String regulator, String areaOfFocus, String owner,
            String status, Boolean noControl, Long instrumentId,
            String act, Boolean hasReturns, String state, String cells, String riskView, Integer departmentId,
            Boolean active, Pageable p) {
        List<ObligationRegisterItem> rows = buildRegisterRows();
        if (departmentId != null) {
            java.util.Set<Long> ids = classifications.findByAssignedDepartmentId(departmentId).stream()
                .map(ObligationClassification::getObligationId).collect(java.util.stream.Collectors.toSet());
            rows = rows.stream().filter(r -> ids.contains(r.getObligationId())).toList();
        }
        if (active != null) {
            rows = rows.stream().filter(r -> r.isActive() == active).toList();
        }
        Set<String> heatmapCells = parseHeatmapCells(cells);
        boolean residual = "residual".equalsIgnoreCase(riskView);
        List<ObligationRegisterItem> filtered = rows.stream()
            .filter(item -> matches(item, q, risk, regulator, areaOfFocus, owner, status, noControl, instrumentId, act, hasReturns, state))
            .filter(item -> heatmapCells == null || inHeatmapCells(item, heatmapCells, residual))
            .sorted(registerComparator(p))
            .toList();
        int total = filtered.size();
        int start = (int) p.getOffset();
        int end = Math.min(start + p.getPageSize(), total);
        List<ObligationRegisterItem> page = start >= total ? List.of() : filtered.subList(start, end);
        return new PageImpl<>(page, p, total);
    }

    public ObligationStats getStats() {
        List<ObligationRegisterItem> rows = buildRegisterRows();
        long total = rows.size();
        long activeCount = rows.stream().filter(ObligationRegisterItem::isActive).count();
        long inactiveCount = total - activeCount;

        List<ObligationRegisterItem> activeRows = rows.stream().filter(ObligationRegisterItem::isActive).toList();
        long highRisk = activeRows.stream().filter(i ->
                "Critical".equals(i.getInherentRiskRating()) || "High".equals(i.getInherentRiskRating())
                    || "Critical".equals(i.getTenantRiskRating()) || "High".equals(i.getTenantRiskRating())).count();
        long gaps = activeRows.stream().filter(i -> Boolean.TRUE.equals(i.getHasGap())).count();
        long gapRequirements = activeRows.stream().mapToLong(i -> i.getGapRequirementCount() == null ? 0 : i.getGapRequirementCount()).sum();
        long totalRequirements = activeRows.stream().mapToLong(i -> i.getRequirementCount() == null ? 0 : i.getRequirementCount()).sum();
        long compliant = activeRows.stream().filter(i -> ComplianceState.COMPLIANT.equals(i.getComplianceState())).count();
        long partial = activeRows.stream().filter(i -> ComplianceState.PARTIAL.equals(i.getComplianceState())).count();
        long nonCompliant = activeRows.stream().filter(i -> ComplianceState.NON_COMPLIANT.equals(i.getComplianceState())).count();
        long notAssessed = activeRows.stream().filter(i -> ComplianceState.NOT_ASSESSED.equals(i.getComplianceState())).count();
        long noRequirements = activeRows.stream().filter(i -> ComplianceState.NO_REQUIREMENTS.equals(i.getComplianceState())).count();
        long withReturns = activeRows.stream().filter(i -> i.getLinkedReturnIds() != null
                && !i.getLinkedReturnIds().isEmpty()).count();
        long underReview = activeRows.stream().filter(i -> i.getApplicability() == null
                || !i.getApplicability().equals("applicable")
                || "unclassified".equals(i.getStatus())).count();

        Set<String> regulators = rows.stream()
            .map(ObligationRegisterItem::getRegulatorAbbreviation)
            .filter(Objects::nonNull).filter(s -> !s.isBlank())
            .collect(Collectors.toCollection(TreeSet::new));
        Set<String> themes = rows.stream()
            .map(ObligationRegisterItem::getAreaOfFocus)
            .filter(Objects::nonNull).filter(s -> !s.isBlank())
            .collect(Collectors.toCollection(TreeSet::new));
        // Only real assignments: the seeded "control owner" text (hundreds of free-text variants)
        // made the owner filter unusable.
        Set<String> owners = rows.stream()
            .filter(i -> i.getAssignedOwnerId() != null || i.getAssignedOwnerUserId() != null)
            .map(ObligationRegisterItem::getAssignedOwnerName)
            .filter(Objects::nonNull).filter(s -> !s.isBlank())
            .collect(Collectors.toCollection(TreeSet::new));
        Set<String> acts = rows.stream()
            .map(ObligationRegisterItem::getActName)
            .filter(Objects::nonNull).filter(s -> !s.isBlank())
            .collect(Collectors.toCollection(TreeSet::new));

        return ObligationStats.builder()
            .total(total).activeCount(activeCount).inactiveCount(inactiveCount)
            .highRisk(highRisk).gaps(gaps).gapRequirements(gapRequirements).totalRequirements(totalRequirements)
            .compliant(compliant).partial(partial).nonCompliant(nonCompliant).notAssessed(notAssessed).noRequirements(noRequirements)
            .withReturns(withReturns).underReview(underReview)
            .regulators(List.copyOf(regulators))
            .themes(List.copyOf(themes))
            .owners(List.copyOf(owners))
            .riskLevels(RISK_LEVELS)
            .risks(RISK_LEVELS)
            .areas(List.copyOf(themes))
            .acts(List.copyOf(acts))
            .build();
    }

    @Transactional
    public void setActive(Long obligationId, boolean active, List<Integer> activateControlIds, Integer userId) {
        Obligation o = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        o.setActive(active);
        obligationRepo.save(o);
        if (active && activateControlIds != null && !activateControlIds.isEmpty()) {
            controlService.activateByIds(activateControlIds, userId);
        }
        evictRegisterCache();
        audit.log(userId, active ? "obligation_activated" : "obligation_deactivated", "obligation", obligationId, Map.of());
    }

    @Transactional
    public int bulkActivation(com.atheris.compliance.tenant.backend.shared.dto.BulkActivationRequest req, Integer userId) {
        if (req.getIds() == null || req.getIds().isEmpty()) return 0;
        boolean active = req.isActive();
        int changed = 0;
        for (Obligation o : obligationRepo.findAllById(req.getIds())) {
            if (o.isActive() == active) continue;
            o.setActive(active);
            obligationRepo.save(o);
            changed++;
        }
        if (active && req.getActivateControlIds() != null && !req.getActivateControlIds().isEmpty()) {
            controlService.activateByIds(req.getActivateControlIds(), userId);
        }
        evictRegisterCache();
        audit.log(userId, active ? "obligations_bulk_activated" : "obligations_bulk_deactivated", "obligation", null,
            Map.of("count", String.valueOf(changed)));
        return changed;
    }

    @Transactional(readOnly = true)
    public List<LinkedControlOption> linkedControls(List<Long> obligationIds) {
        if (obligationIds == null || obligationIds.isEmpty()) return List.of();
        Map<Long, Set<Integer>> controlIdsByObligation = new HashMap<>();
        Set<Integer> allControlIds = new HashSet<>();
        for (ObligationClassification c : classifications.findByObligationIdIn(obligationIds)) {
            Set<Integer> ids = c.getLinkedControlIds() == null ? Set.of() : new HashSet<>(c.getLinkedControlIds());
            controlIdsByObligation.put(c.getObligationId(), ids);
            allControlIds.addAll(ids);
        }
        if (allControlIds.isEmpty()) return List.of();
        Map<Integer, Control> byId = new HashMap<>();
        for (Control c : controlRepo.findAllById(allControlIds)) byId.put(c.getControlId(), c);
        List<LinkedControlOption> out = new ArrayList<>();
        for (Map.Entry<Long, Set<Integer>> e : controlIdsByObligation.entrySet()) {
            Long obligationId = e.getKey();
            for (Integer controlId : e.getValue()) {
                Control c = byId.get(controlId);
                if (c == null) continue;
                out.add(LinkedControlOption.builder()
                    .controlId(c.getControlId())
                    .controlNumber(c.getControlNumber())
                    .name(c.getName())
                    .status(c.getStatus())
                    .obligationId(obligationId)
                    .build());
            }
        }
        return out;
    }

    /** Every non-deleted obligation as a register row (same regulator/act resolution the register shows). */
    public List<ObligationRegisterItem> registerRows() {
        return buildRegisterRows();
    }

    /** Drops the short-lived register cache so the next read reflects writes made elsewhere (e.g. bulk import). */
    public void evictRegisterCache() {
        cachedRows = null;
        cacheTimestamp = 0;
    }

    /** Abbreviation for display/filtering, falling back to the name when the regulator has none. */
    private static String regulatorAbbrev(TenantRegulator r) {
        if (r == null) return null;
        return r.getAbbreviation() != null && !r.getAbbreviation().isBlank() ? r.getAbbreviation() : r.getName();
    }

    /** Register "Risk" display value: the tenant override, else the platform-inherent rating. */
    private static String riskRatingOf(ObligationClassification c) {
        if (c == null) return null;
        return c.getTenantRiskRating() != null ? c.getTenantRiskRating() : c.getInherentRiskRating();
    }

    /** Derived residual risk per obligation: its linked controls' latest accepted tests against the configured rule. */
    public Map<Long, ObligationResidual.Result> residualByObligation(Collection<ObligationClassification> classes) {
        if (classes.isEmpty()) return Map.of();
        Set<Integer> controlIds = classes.stream()
            .map(ObligationClassification::getLinkedControlIds)
            .filter(Objects::nonNull)
            .flatMap(List::stream)
            .collect(Collectors.toSet());
        Map<Integer, String> latestResult = complianceResults(controlIds);
        com.atheris.compliance.tenant.backend.modules.risk.service.ResidualRule rule = complianceSettings.residualRule();
        Map<Long, ObligationResidual.Result> out = new HashMap<>();
        for (ObligationClassification c : classes) {
            if (c.getObligationId() == null) continue;
            List<Integer> ids = c.getLinkedControlIds() == null ? List.of() : c.getLinkedControlIds();
            out.put(c.getObligationId(), ObligationResidual.compute(
                c.getImpactRating(), c.getLikelihoodRating(), ids, latestResult, rule));
        }
        return out;
    }

    /** Worst obligation risk band per instrument (the tenant's own risk view), matching the dashboard heatmap. */
    public Map<Long, String> universeRiskByInstrument(Collection<Long> instrumentIds) {
        if (instrumentIds == null || instrumentIds.isEmpty()) return Map.of();
        List<Obligation> active = obligationRepo.findByInstrumentIdIn(instrumentIds).stream()
            .filter(o -> o.isActive() && !"deleted".equals(o.getStatus()))
            .toList();
        if (active.isEmpty()) return Map.of();
        Map<Long, Long> obligationToInstrument = new HashMap<>();
        for (Obligation o : active) obligationToInstrument.put(o.getObligationId(), o.getInstrumentId());
        List<ObligationClassification> classes = classifications.findByObligationIdIn(obligationToInstrument.keySet()).stream()
            .filter(c -> "applicable".equals(c.getApplicability()))
            .toList();
        boolean residual = "RESIDUAL".equalsIgnoreCase(complianceSettings.riskView());
        Map<Long, ObligationResidual.Result> residuals = residual ? residualByObligation(classes) : Map.of();
        Map<Long, String> worst = new HashMap<>();
        for (ObligationClassification c : classes) {
            Long instrumentId = obligationToInstrument.get(c.getObligationId());
            if (instrumentId == null) continue;
            String band = residual ? residualBand(residuals.get(c.getObligationId())) : inherentBandOf(c);
            if (band == null || band.isBlank()) band = com.atheris.compliance.common.risk.RiskBands.UNRATED;
            String current = worst.get(instrumentId);
            if (current == null || bandRank(band) > bandRank(current)) worst.put(instrumentId, band);
        }
        return worst;
    }

    private static String residualBand(ObligationResidual.Result r) {
        return r == null ? null : r.band();
    }

    private static String inherentBandOf(ObligationClassification c) {
        String band = ObligationClassification.inherentBand(c.getImpactRating(), c.getLikelihoodRating());
        return band != null && !band.isBlank() ? band : c.getInherentRiskRating();
    }

    private static int bandRank(String band) {
        if (band == null) return 0;
        return switch (band.trim()) {
            case "Critical" -> 4;
            case "High" -> 3;
            case "Moderate", "Medium" -> 2;
            case "Low" -> 1;
            default -> 0;
        };
    }

    private Map<Integer, String> latestAcceptedResults(Collection<Integer> controlIds) {
        if (controlIds.isEmpty()) return Map.of();
        Map<Integer, ControlTestResult> latest = new HashMap<>();
        for (ControlTestResult t : controlTestResults.findByControlIdInOrderByTestDateDesc(controlIds)) {
            if (!WorkflowStatus.REVIEW_ACCEPTED.equals(t.getReviewStatus())) continue;
            ControlTestResult cur = latest.get(t.getControlId());
            if (cur == null || isLaterTest(t, cur)) latest.put(t.getControlId(), t);
        }
        Map<Integer, String> out = new HashMap<>();
        latest.forEach((id, t) -> out.put(id, t.getResult()));
        return out;
    }

    private Map<Integer, LocalDate> nextOpenTaskDue(Collection<Integer> controlIds) {
        if (controlIds == null || controlIds.isEmpty()) return Map.of();
        Map<Integer, LocalDate> out = new HashMap<>();
        for (var t : controlTasks.findByControlIdInAndStatusIn(new ArrayList<>(controlIds),
                List.of(WorkflowStatus.TASK_PENDING, WorkflowStatus.TASK_IN_PROGRESS, WorkflowStatus.TASK_OVERDUE))) {
            if (t.getDueDate() == null) continue;
            LocalDate cur = out.get(t.getControlId());
            if (cur == null || t.getDueDate().isBefore(cur)) out.put(t.getControlId(), t.getDueDate());
        }
        return out;
    }

    private Map<Integer, Long> openFindingCounts(Collection<Integer> controlIds) {
        if (controlIds == null || controlIds.isEmpty()) return Map.of();
        List<String> open = List.of(WorkflowStatus.FINDING_OPEN, WorkflowStatus.FINDING_IN_REMEDIATION, WorkflowStatus.FINDING_REMEDIATED);
        return findingRepo.findByLinkedControlIdIn(new ArrayList<>(controlIds)).stream()
            .filter(f -> f.getLinkedControlId() != null && open.contains(f.getStatus()))
            .collect(Collectors.groupingBy(Finding::getLinkedControlId, Collectors.counting()));
    }

    private static boolean isLaterTest(ControlTestResult a, ControlTestResult b) {
        LocalDate da = a.getTestDate(), db = b.getTestDate();
        if (da != null && db != null && !da.equals(db)) return da.isAfter(db);
        if (da != null && db == null) return true;
        if (da == null && db != null) return false;
        return a.getTestId() != null && b.getTestId() != null && a.getTestId() > b.getTestId();
    }

    private TenantRegulator tenantRegulatorFor(Obligation ob) {
        return ob.getTenantRegulatorId() != null
            ? tenantRegulatorRepo.findById(ob.getTenantRegulatorId()).orElse(null) : null;
    }

    private List<ObligationRegisterItem> buildRegisterRows() {
        long now = System.currentTimeMillis();
        if (cachedRows != null && (now - cacheTimestamp) < CACHE_TTL_MS) {
            return cachedRows;
        }
        List<ObligationRegisterItem> rows = buildRegisterRowsInternal();
        cachedRows = rows;
        cacheTimestamp = now;
        return rows;
    }

    private List<ObligationRegisterItem> buildRegisterRowsInternal() {
        List<Obligation> allObligations = obligationRepo.findAll().stream()
            .filter(o -> !"deleted".equals(o.getStatus()))
            .toList();
        Map<Long, ObligationClassification> classByObligation = classifications.findAll().stream()
            .filter(c -> c.getObligationId() != null)
            .collect(Collectors.toMap(ObligationClassification::getObligationId, c -> c, (a, b) -> a));
        Map<Long, List<Long>> returnsByObligation = obligationRepo.findAllReturnLinks().stream()
            .collect(Collectors.groupingBy(
                ObligationRepository.ObligationReturnRow::getObligationId,
                Collectors.mapping(ObligationRepository.ObligationReturnRow::getReturnId, Collectors.toList())));
        Set<Long> returnIds = returnsByObligation.values().stream().flatMap(List::stream).collect(Collectors.toSet());
        Map<Long, String> returnNameById = returnRepo.findAllById(returnIds).stream()
            .collect(Collectors.toMap(RegulatoryReturn::getReturnId, RegulatoryReturn::getReturnName, (a, b) -> a));

        Set<Long> uniqueInstrumentIds = allObligations.stream()
            .map(Obligation::getInstrumentId).filter(Objects::nonNull).collect(Collectors.toSet());

        // per-obligation sanction links (V29 join) — fallback to instrument-wide if none linked yet
        Map<Long, List<Long>> sanctionIdsByObligation = obligationSanctionRepo.findAllSanctionLinks().stream()
            .collect(Collectors.groupingBy(
                ObligationSanctionRepository.ObligationSanctionRow::getObligationId,
                Collectors.mapping(ObligationSanctionRepository.ObligationSanctionRow::getSanctionId, Collectors.toList())));
        Set<Long> allLinkedSanctionIds = sanctionIdsByObligation.values().stream().flatMap(List::stream).collect(Collectors.toSet());
        Map<Long, RegulatorySanction> sanctionById = allLinkedSanctionIds.isEmpty() ? Map.of()
            : sanctionRepo.findAllById(allLinkedSanctionIds).stream()
                .collect(Collectors.toMap(RegulatorySanction::getSanctionId, s -> s, (a, b) -> a));
        Map<Long, List<RegulatorySanction>> sanctionsByInstrument = sanctionRepo.findByInstrumentIdIn(uniqueInstrumentIds).stream()
            .filter(s -> s.getInstrumentId() != null)
            .collect(Collectors.groupingBy(RegulatorySanction::getInstrumentId));

        Map<Long, RequirementSummary> requirementSummaries = requirementService.summaries(
            allObligations.stream().map(Obligation::getObligationId).toList());

        Map<Long, ObligationResidual.Result> residualByObligation = residualByObligation(classByObligation.values());

        Map<Long, PlatformInstrumentDetail> detailCache = platform.getInstrumentDetailsBulk(new ArrayList<>(uniqueInstrumentIds));

        // Standalone obligations (no platform instrument) carry their regulator locally — one query for all.
        boolean anyTenantRegulator = allObligations.stream().anyMatch(o -> o.getTenantRegulatorId() != null);
        Map<Long, TenantRegulator> tenantRegulatorById = anyTenantRegulator
            ? tenantRegulatorRepo.findAll().stream().collect(Collectors.toMap(TenantRegulator::getId, r -> r, (a, b) -> a))
            : Map.of();

        Map<Long, List<Finding>> activeFindingsByObligation = allObligations.isEmpty() ? Map.of()
            : findingRepo.findByLinkedObligationIdIn(allObligations.stream().map(Obligation::getObligationId).toList())
                .stream()
                .filter(f -> f.getLinkedObligationId() != null && !WorkflowStatus.FINDING_CLOSED.equals(f.getStatus()))
                .collect(Collectors.groupingBy(Finding::getLinkedObligationId));

        List<ObligationRegisterItem> rows = new ArrayList<>();
        for (Obligation ob : allObligations) {
            ObligationClassification c = classByObligation.get(ob.getObligationId());
            PlatformInstrumentDetail d = ob.getInstrumentId() != null
                ? detailCache.get(ob.getInstrumentId()) : null;
            TenantRegulator tr = d == null && ob.getTenantRegulatorId() != null
                ? tenantRegulatorById.get(ob.getTenantRegulatorId()) : null;
            List<Long> linkedReturnIds = returnsByObligation.getOrDefault(ob.getObligationId(), List.of());
            List<String> returnNames = linkedReturnIds.stream()
                .map(id -> returnNameById.get(id)).filter(Objects::nonNull).toList();

            List<RegulatorySanction> sanctionsForRow;
            List<Long> linkedSids = sanctionIdsByObligation.get(ob.getObligationId());
            if (linkedSids != null && !linkedSids.isEmpty()) {
                sanctionsForRow = linkedSids.stream().map(sanctionById::get).filter(Objects::nonNull).toList();
            } else {
                sanctionsForRow = ob.getInstrumentId() != null
                    ? sanctionsByInstrument.getOrDefault(ob.getInstrumentId(), List.of())
                    : List.of();
            }

            rows.add(ObligationRegisterItem.builder()
                .obligationId(ob.getObligationId())
                .name(ob.getName())
                .title(ob.getTitle())
                .obligationNumber(ob.getObligationNumber())
                .description(ob.getDescription())
                .plainEnglishStatement(ob.getPlainEnglishStatement())
                .sectionReference(ob.getSectionReference())
                .areaOfFocus(ob.getAreaOfFocus())
                .obligationType(ob.getObligationType())
                .recurringDeadlineType(ob.getRecurringDeadlineType())
                .riskDescription(ob.getRiskDescription())
                .effectiveDate(ob.getEffectiveDate())
                .actName(ob.getActName())
                .regulationId(ob.getRegulationId())
                .instrumentId(ob.getInstrumentId())
                .sourceTitle(d != null ? d.getSourceTitle() : "Standalone obligation")
                .regulatorAbbreviation(d != null ? d.getRegulatorAbbreviation() : regulatorAbbrev(tr))
                .regulatorName(d != null ? d.getRegulatorName() : (tr != null ? tr.getName() : null))
                .tenantRegulatorId(ob.getTenantRegulatorId())
                .applicability(c != null ? c.getApplicability() : null)
                .tenantRiskRating(c != null ? c.getTenantRiskRating() : null)
                .riskRating(riskRatingOf(c))
                .inherentRiskRating(c != null ? c.getInherentRiskRating() : null)
                .inherentLikelihood(ob.getInherentLikelihood())
                .inherentImpact(ob.getInherentImpact())
                .residualRiskRating(c != null && residualByObligation.get(ob.getObligationId()) != null
                    ? residualByObligation.get(ob.getObligationId()).band() : null)
                .residualLikelihood(c != null && residualByObligation.get(ob.getObligationId()) != null
                    ? residualByObligation.get(ob.getObligationId()).likelihood() : null)
                .impactRating(c != null ? c.getImpactRating() : null)
                .likelihoodRating(c != null ? c.getLikelihoodRating() : null)
                .assignedOwnerName(ownerNameOrTeam(c))
                .assignedOwnerId(c != null ? c.getAssignedOwnerId() : null)
                .assignedOwnerUserId(c != null ? c.getAssignedOwnerUserId() : null)
                .controlOwner(ob.getControlOwner())
                .assignedDepartment(c != null ? c.getAssignedDepartment() : null)
                .status(c != null ? c.getStatus() : ob.getStatus())
                .linkedControlIds(c != null ? c.getLinkedControlIds() : null)
                .controlCount(c != null && c.getLinkedControlIds() != null ? c.getLinkedControlIds().size() : 0)
                .active(ob.isActive())
                .requirementCount(requirementSummaries.get(ob.getObligationId()).getRequirementCount())
                .coveredRequirementCount(requirementSummaries.get(ob.getObligationId()).getCoveredCount())
                .gapRequirementCount(requirementSummaries.get(ob.getObligationId()).getGapCount())
                .complianceState(requirementSummaries.get(ob.getObligationId()).getState())
                .hasGap(requirementSummaries.get(ob.getObligationId()).isHasGap())
                .linkedReturnIds(linkedReturnIds)
                .returnNames(returnNames)
                .activeFindingsCount(activeFindingsByObligation.getOrDefault(ob.getObligationId(), List.of()).size())
                .latestActiveFindingId(activeFindingsByObligation.getOrDefault(ob.getObligationId(), List.of())
                    .stream().map(Finding::getFindingId).max(Comparator.naturalOrder()).orElse(null))
                .classificationVersion(c != null ? c.getClassificationVersion() : null)
                .classifiedAt(c != null ? c.getClassifiedAt() : null)
                .sanctions(toSanctionItems(sanctionsForRow))
                .build());
        }
        return rows;
    }

    private boolean matches(ObligationRegisterItem i, String q, String risk, String regulator,
                            String areaOfFocus, String owner, String status, Boolean noControl,
                            Long instrumentId, String act, Boolean hasReturns, String state) {
        if (instrumentId != null && !instrumentId.equals(i.getInstrumentId())) return false;
        if (state != null && !state.isBlank() && !state.equalsIgnoreCase(i.getComplianceState())) return false;
        if (noControl != null && noControl && !Boolean.TRUE.equals(i.getHasGap())) return false;
        if (hasReturns != null) {
            boolean has = i.getLinkedReturnIds() != null && !i.getLinkedReturnIds().isEmpty();
            if (hasReturns != has) return false;
        }
        if (act != null && !act.isBlank() && !act.equals(i.getActName())) return false;
        if (risk != null && !risk.isBlank()
                && !risk.equals(i.getTenantRiskRating()) && !risk.equals(i.getInherentRiskRating())) return false;
        if (regulator != null && !regulator.isBlank()) {
            boolean regMatch = regulator.equals(i.getRegulatorAbbreviation()) || regulator.equals(i.getRegulatorName());
            if (!regMatch) return false;
        }
        if (areaOfFocus != null && !areaOfFocus.isBlank() && !areaOfFocus.equals(i.getAreaOfFocus())) return false;
        if (owner != null && !owner.isBlank() && !owner.equals(i.getAssignedOwnerName())) return false;
        if ("under_review".equals(status)) {
            boolean underReview = i.getApplicability() == null
                || !i.getApplicability().equals("applicable")
                || "unclassified".equals(i.getStatus());
            if (!underReview) return false;
        } else if (status != null && !status.isBlank() && !status.equals(i.getStatus())) {
            return false;
        }
        if (q != null && !q.isBlank()) {
            String needle = q.toLowerCase();
            boolean match = contains(i.getDescription(), needle)
                || contains(i.getPlainEnglishStatement(), needle)
                || contains(i.getTitle(), needle)
                || contains(i.getActName(), needle)
                || contains(i.getSourceTitle(), needle)
                || contains(i.getRegulatorAbbreviation(), needle)
                || contains(i.getRegulatorName(), needle);
            if (!match) return false;
        }
        return true;
    }

    /**
     * Risk-heatmap drill-down: {@code cells} is "impact|likelihood" pairs joined by ';'.
     * Returns null when absent, so the filter is skipped.
     */
    private static Set<String> parseHeatmapCells(String cells) {
        if (cells == null || cells.isBlank()) return null;
        return Arrays.stream(cells.split(";"))
            .map(String::trim)
            .filter(s -> s.contains("|"))
            .collect(Collectors.toSet());
    }

    /**
     * Same population and axes as {@code DashboardV2Service.getRiskHeatmap}: applicable obligations,
     * impact axis = classification impact, likelihood axis = classification likelihood (inherent) or
     * the derived residual likelihood (residual) — so a heatmap cell's count equals the drilled total.
     */
    private static boolean inHeatmapCells(ObligationRegisterItem i, Set<String> cells, boolean residual) {
        if (!"applicable".equals(i.getApplicability())) return false;
        String impact = i.getImpactRating();
        String likelihood = residual ? i.getResidualLikelihood() : i.getLikelihoodRating();
        if (impact == null || likelihood == null) return false;
        return cells.contains(impact + "|" + likelihood);
    }

    private static boolean contains(String s, String needle) {
        return s != null && s.toLowerCase().contains(needle);
    }

    private List<ObligationRegisterItem.SanctionItem> toSanctionItems(List<RegulatorySanction> list) {
        if (list == null || list.isEmpty()) return null;
        return list.stream()
            .map(s -> ObligationRegisterItem.SanctionItem.builder()
                .sanctionType(s.getSanctionType())
                .sanctionAmountNaira(s.getSanctionAmountNaira())
                .sanctionAmountPerDay(s.getSanctionAmountPerDay())
                .liableRoles(s.getLiableRoles())
                .severityScore(s.getSeverityScore())
                .hasBeenEnforced(s.getHasBeenEnforced())
                .description(s.getDescription())
                .sourceSectionReference(s.getSourceSectionReference())
                .riskExplanation(s.getRiskExplanation())
                .penaltyDetails(s.getPenaltyDetails())
                .regulationId(s.getRegulationId())
                .actName(s.getRegulationName())
                .build())
            .toList();
    }

    private List<ObligationDetailView.SanctionItem> toDetailSanctionItems(List<RegulatorySanction> list) {
        if (list == null || list.isEmpty()) return null;
        return list.stream()
            .map(s -> ObligationDetailView.SanctionItem.builder()
                .sanctionId(s.getSanctionId())
                .sanctionType(s.getSanctionType())
                .sanctionAmountNaira(s.getSanctionAmountNaira())
                .sanctionAmountPerDay(s.getSanctionAmountPerDay())
                .penaltyType(s.getPenaltyType())
                .liableRoles(s.getLiableRoles())
                .severityScore(s.getSeverityScore())
                .hasBeenEnforced(s.getHasBeenEnforced())
                .description(s.getDescription())
                .sourceSectionReference(s.getSourceSectionReference())
                .riskExplanation(s.getRiskExplanation())
                .penaltyDetails(s.getPenaltyDetails())
                .regulationId(s.getRegulationId())
                .actName(s.getRegulationName())
                .build())
            .toList();
    }

    private Comparator<ObligationRegisterItem> registerComparator(Pageable p) {
        Comparator<ObligationRegisterItem> cmp;
        String sort = p.getSort().isSorted()
            ? p.getSort().iterator().next().getProperty() : "description";
        boolean asc = !p.getSort().isSorted() || p.getSort().iterator().next().isAscending();
        cmp = switch (sort) {
            case "obligationNumber" -> Comparator.comparing(
                i -> i.getObligationNumber() != null ? i.getObligationNumber() : Integer.MAX_VALUE);
            case "sourceTitle", "title" -> Comparator.comparing(i -> nullSafe(i.getTitle() != null ? i.getTitle() : i.getSourceTitle()));
            case "regulator", "regulatorAbbreviation" -> Comparator.comparing(i -> nullSafe(i.getRegulatorAbbreviation()));
            case "tenantRiskRating", "inherentRiskRating", "riskRating", "risk" -> riskComparator();
            case "assignedOwnerName" -> Comparator.comparing(i -> nullSafe(i.getAssignedOwnerName()));
            case "status" -> Comparator.comparing(i -> nullSafe(i.getStatus()));
            default -> Comparator.comparing(i -> nullSafe(i.getDescription()));
        };
        return asc ? cmp : cmp.reversed();
    }

    private static Comparator<ObligationRegisterItem> riskComparator() {
        Map<String, Integer> order = Map.of("Critical", 4, "High", 3, "Moderate", 2, "Low", 1);
        return Comparator.comparingInt(i -> {
            String key = i.getTenantRiskRating() != null ? i.getTenantRiskRating() : i.getInherentRiskRating();
            return key != null ? order.getOrDefault(key, 0) : 0;
        });
    }

    private static String nullSafe(String s) { return s != null ? s : ""; }

    private String ownerNameOrTeam(ObligationClassification c) {
        String name = c != null ? c.getAssignedOwnerName() : null;
        if (name != null && !name.isBlank()) return name;
        return complianceSettings.complianceTeamEmail() == null ? null : "Compliance Team";
    }

    private boolean isGap(Long obligationId) {
        RequirementSummary summary = requirementService.summaries(List.of(obligationId)).get(obligationId);
        return summary != null && summary.isHasGap();
    }

    private void notifyGapTask(Obligation ob, ObligationClassification c, Integer actorUserId) {
        if (ob == null || c == null || !ob.isActive()) return;
        if (c.getAssignedOwnerId() == null) return;
        String to = ownerRepo.findById(c.getAssignedOwnerId())
            .map(Owner::getEmail).filter(e -> e != null && !e.isBlank()).orElse(null);
        if (to == null) return;
        if (actorUserId != null) {
            String actorEmail = userRepo.findById(actorUserId).map(User::getEmail).orElse(null);
            if (to.equalsIgnoreCase(actorEmail)) return;
        }
        try {
            Map<String, String> vars = new HashMap<>();
            String title = ob.getTitle() != null && !ob.getTitle().isBlank() ? ob.getTitle() : ob.getName();
            String risk = c.getTenantRiskRating() != null ? c.getTenantRiskRating() : c.getInherentRiskRating();
            vars.put("recipientName", c.getAssignedOwnerName() != null ? c.getAssignedOwnerName() : "");
            vars.put("obligationTitle", title != null ? title : "");
            vars.put("riskRating", risk != null ? risk : "Unrated");
            vars.put("actName", ob.getActName() != null ? ob.getActName() : "");
            vars.put("areaOfFocus", ob.getAreaOfFocus() != null ? ob.getAreaOfFocus() : "");
            var rendered = templates.render(
                com.atheris.compliance.tenant.backend.shared.util.EscalationConstants.KEY_TASK_ASSIGNED, vars);
            if (rendered.subject() == null) return;
            email.send(to, rendered.subject(), rendered.body(), "/obligations/" + ob.getObligationId());
        } catch (Throwable e) {
            log.warn("Obligation gap-task mail failed for obligation {}: {}", ob.getObligationId(), e.getMessage());
        }
    }

    // ------------------------------------------------------------------ CRUD

    @Transactional
    public ObligationRegisterItem createObligation(ObligationRequest req, Integer userId) {
        if (req.getInstrumentId() != null && !obligationRepo.existsById(req.getInstrumentId()))
            throw new IllegalArgumentException("Instrument not found: " + req.getInstrumentId());
        Obligation ob = Obligation.builder()
            .instrumentId(req.getInstrumentId())
            .name(req.getName())
            .obligationNumber(nextObligationNumber())
            .tenantRegulatorId(req.getTenantRegulatorId())
            .description(req.getDescription())
            .areaOfFocus(req.getAreaOfFocus())
            .sectionReference(req.getSectionReference())
            .obligationType(req.getObligationType())
            .recurringDeadlineType(req.getRecurringDeadlineType())
            .effectiveDate(req.getEffectiveDate())
            .status("active")
            .active(req.getActive() == null || req.getActive())
            .source("manual")
            .build();
        Obligation saved = obligationRepo.save(ob);
        evictRegisterCache();

        ObligationClassification c = ObligationClassification.builder()
            .instrumentId(saved.getInstrumentId())
            .obligationId(saved.getObligationId())
            .status("active")
            .classificationVersion(1)
            .applicability("applicable")
            .classifiedByUserId(userId)
            .classifiedAt(Instant.now())
            .impactRating(req.getImpactRating())
            .likelihoodRating(req.getLikelihoodRating())
                        .linkedControlIds(req.getLinkedControlIds() == null
                ? List.of() : new ArrayList<>(new LinkedHashSet<>(req.getLinkedControlIds())))
            .build();
        classifications.save(c);
        applyRiskAxes(saved, c);
        if (req.getObligationTexts() != null) requirementService.replaceTexts(saved.getObligationId(), req.getObligationTexts(), userId);
        requirementService.applyObligationControls(saved.getObligationId(), c.getLinkedControlIds());
        if (c.getLinkedControlIds() != null && !c.getLinkedControlIds().isEmpty()) autoCloseGapFindings(saved.getObligationId(), userId);

        audit.log(userId, "obligation_created", "obligation", saved.getObligationId(),
            java.util.Collections.singletonMap("instrumentId", saved.getInstrumentId()));
        if (isGap(saved.getObligationId())) notifyGapTask(saved, c, userId);
        return toRegisterItem(saved, c, null, List.of(), List.of());
    }

    @Transactional
    public ObligationRegisterItem updateObligation(Long obligationId, ObligationRequest req, Integer userId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        if ("deleted".equals(ob.getStatus()))
            throw new IllegalArgumentException("Obligation is deleted: " + obligationId);
        if (req.getInstrumentId() != null && !obligationRepo.existsById(req.getInstrumentId()))
            throw new IllegalArgumentException("Instrument not found: " + req.getInstrumentId());
        if (req.getName() != null) ob.setName(req.getName());
        if (req.getDescription() != null) ob.setDescription(req.getDescription());
        if (req.getAreaOfFocus() != null) ob.setAreaOfFocus(req.getAreaOfFocus());
        if (req.getSectionReference() != null) ob.setSectionReference(req.getSectionReference());
        if (req.getObligationType() != null) ob.setObligationType(req.getObligationType());
        if (req.getRecurringDeadlineType() != null) ob.setRecurringDeadlineType(req.getRecurringDeadlineType());
        if (req.getEffectiveDate() != null) ob.setEffectiveDate(req.getEffectiveDate());
        if (req.getTenantRegulatorId() != null) ob.setTenantRegulatorId(req.getTenantRegulatorId());
        if (req.getActive() != null) ob.setActive(req.getActive());
        ob.setInstrumentId(req.getInstrumentId() != null ? req.getInstrumentId() : ob.getInstrumentId());
        boolean wasGap = isGap(obligationId);
        Obligation saved = obligationRepo.save(ob);
        evictRegisterCache();

        ObligationClassification c = loadOrCreateClassification(ob, userId);
        recordHistory(c, ob, req.getChangeReason(), userId);
        if (req.getImpactRating() != null) c.setImpactRating(req.getImpactRating());
        if (req.getLikelihoodRating() != null) c.setLikelihoodRating(req.getLikelihoodRating());
        if (req.getObligationTexts() != null) requirementService.replaceTexts(obligationId, req.getObligationTexts(), userId);
        if (req.getLinkedControlIds() != null) {
            List<Integer> selected = new ArrayList<>(new LinkedHashSet<>(req.getLinkedControlIds()));
            classifications.save(c);
            requirementService.applyObligationControls(obligationId, selected);
            if (!selected.isEmpty()) autoCloseGapFindings(obligationId, userId);
            c = classifications.findByObligationId(obligationId).orElse(c);
        }
        classifications.save(c);
        applyRiskAxes(saved, c);
        audit.log(userId, "obligation_updated", "obligation", obligationId, Map.of());
        if (!wasGap && isGap(obligationId)) notifyGapTask(saved, c, userId);
        return toRegisterItem(saved, c, null, List.of(), List.of());
    }

    private void applyRiskAxes(Obligation ob, ObligationClassification c) {
        if (c.getImpactRating() == null || c.getLikelihoodRating() == null) return;
        String band = ObligationClassification.inherentBand(c.getImpactRating(), c.getLikelihoodRating());
        ob.setInherentImpact(c.getImpactRating());
        ob.setInherentLikelihood(c.getLikelihoodRating());
        if (band != null) {
            ob.setInherentRiskRating(band);
            c.setInherentRiskRating(band);
            if (c.getTenantRiskRating() == null) c.setTenantRiskRating(band);
        }
        obligationRepo.save(ob);
        classifications.save(c);
        evictRegisterCache();
    }

    @Transactional
    public void deleteObligation(Long obligationId, Integer userId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        requirementService.applyObligationControls(obligationId, List.of());
        ob.setStatus("deleted");
        obligationRepo.save(ob);
        classifications.findByObligationId(obligationId).ifPresent(c -> {
            c.setApplicability("not_applicable");
            classifications.save(c);
        });
        evictRegisterCache();
        audit.log(userId, "obligation_deleted", "obligation", obligationId, Map.of());
    }

    private Integer nextObligationNumber() {
        long count = obligationRepo.count();
        int candidate;
        do {
            candidate = (int) ++count;
        } while (obligationRepo.existsByObligationNumber(candidate));
        return candidate;
    }

    private ObligationRegisterItem toRegisterItem(Obligation ob, ObligationClassification c,
            PlatformInstrumentDetail d, List<Long> linkedReturnIds, List<String> returnNames) {
        TenantRegulator tr = d == null ? tenantRegulatorFor(ob) : null;
        RequirementSummary summary = requirementService.summaries(List.of(ob.getObligationId())).get(ob.getObligationId());
        return ObligationRegisterItem.builder()
            .obligationId(ob.getObligationId())
            .name(ob.getName())
            .title(ob.getTitle())
            .obligationNumber(ob.getObligationNumber())
            .description(ob.getDescription())
            .plainEnglishStatement(ob.getPlainEnglishStatement())
            .sectionReference(ob.getSectionReference())
            .areaOfFocus(ob.getAreaOfFocus())
            .obligationType(ob.getObligationType())
            .recurringDeadlineType(ob.getRecurringDeadlineType())
            .riskDescription(ob.getRiskDescription())
            .effectiveDate(ob.getEffectiveDate())
            .actName(ob.getActName())
            .regulationId(ob.getRegulationId())
            .instrumentId(ob.getInstrumentId())
            .sourceTitle(d != null ? d.getSourceTitle() : "Standalone obligation")
            .regulatorAbbreviation(d != null ? d.getRegulatorAbbreviation() : regulatorAbbrev(tr))
            .regulatorName(d != null ? d.getRegulatorName() : (tr != null ? tr.getName() : null))
            .tenantRegulatorId(ob.getTenantRegulatorId())
            .applicability(c != null ? c.getApplicability() : null)
            .tenantRiskRating(c != null ? c.getTenantRiskRating() : null)
            .riskRating(riskRatingOf(c))
            .inherentRiskRating(c != null ? c.getInherentRiskRating() : null)
            .inherentLikelihood(ob.getInherentLikelihood())
            .inherentImpact(ob.getInherentImpact())
            .residualRiskRating(c != null ? c.getResidualRiskRating() : null)
            .assignedOwnerName(ownerNameOrTeam(c))
                .assignedOwnerId(c != null ? c.getAssignedOwnerId() : null)
                .assignedOwnerUserId(c != null ? c.getAssignedOwnerUserId() : null)
            .controlOwner(ob.getControlOwner())
            .assignedDepartment(c != null ? c.getAssignedDepartment() : null)
            .status(c != null ? c.getStatus() : ob.getStatus())
            .linkedControlIds(c != null ? c.getLinkedControlIds() : null)
            .controlCount(c != null && c.getLinkedControlIds() != null ? c.getLinkedControlIds().size() : 0)
            .active(ob.isActive())
            .requirementCount(summary.getRequirementCount())
            .coveredRequirementCount(summary.getCoveredCount())
            .gapRequirementCount(summary.getGapCount())
            .complianceState(summary.getState())
            .hasGap(summary.isHasGap())
            .linkedReturnIds(linkedReturnIds)
            .returnNames(returnNames)
            .classificationVersion(c != null ? c.getClassificationVersion() : null)
            .classifiedAt(c != null ? c.getClassifiedAt() : null)
            .build();
    }

    // ------------------------------------------------------------------ detail

    public ObligationDetailView getObligationDetail(Long obligationId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        ObligationClassification c = classifications.findByObligationId(obligationId).orElse(null);
        PlatformInstrumentDetail d = ob.getInstrumentId() != null ? platform.getInstrumentDetail(ob.getInstrumentId()) : null;
        TenantRegulator tr = d == null ? tenantRegulatorFor(ob) : null;

        List<ObligationDetailView.ControlItem> controls = Collections.emptyList();
        List<Integer> linkedControlIds = c != null ? c.getLinkedControlIds() : null;
        if (linkedControlIds != null && !linkedControlIds.isEmpty()) {
            Map<Integer, Control> byId = controlRepo.findAllById(linkedControlIds).stream()
                .collect(Collectors.toMap(Control::getControlId, x -> x, (a, b) -> a));
            Map<Integer, String> themeNames = controlThemeService.namesById(byId.values().stream()
                .map(Control::getControlThemeId).filter(Objects::nonNull).collect(Collectors.toSet()));
            List<Integer> controlIds = linkedControlIds;
            Map<Integer, LocalDate> nextOpenDue = nextOpenTaskDue(controlIds);
            Map<Integer, Long> openFindings = openFindingCounts(controlIds);
            Map<Integer, String> latestAccepted = latestAcceptedResults(controlIds);
            controls = linkedControlIds.stream()
                .map(byId::get).filter(Objects::nonNull)
                .map(ct -> {
                    long open = openFindings.getOrDefault(ct.getControlId(), 0L);
                    String latest = latestAccepted.get(ct.getControlId());
                    return ObligationDetailView.ControlItem.builder()
                        .controlId(ct.getControlId()).controlNumber(ct.getControlNumber())
                        .name(ct.getName()).controlSummary(ct.getName())
                        .theme(ct.getControlThemeId() == null ? null : themeNames.get(ct.getControlThemeId()))
                        .controlType(ct.getControlType())
                        .controlOwnerName(ct.getControlOwnerName())
                        .testerName(ct.getTesterName())
                        .frequency(ct.getTestFrequency())
                        .nextTestDueDate(nextOpenDue.get(ct.getControlId()))
                        .openFindings(open).status(ct.getStatus())
                        .effectivenessState(ControlEffectiveness.of(latest, open))
                        .effectivenessReason(ControlEffectiveness.reason(latest, null, open))
                        .build();
                })
                .toList();
        }

        List<Long> returnIds = obligationRepo.findLinkedReturnIds(obligationId);
        List<ObligationDetailView.ReturnItem> returns = returnRepo.findAllById(returnIds).stream()
            .map(r -> ObligationDetailView.ReturnItem.builder()
                .returnId(r.getReturnId()).title(r.getReturnName())
                .frequency(r.getFrequency()).frequencyType(r.getFrequencyType())
                .deadline(r.getDeadlineText())
                .responsibleUnit(r.getResponsibleUnit()).responsiblePerson(r.getResponsiblePerson())
                .filingRegulator(r.getFilingRegulator()).build())
            .toList();

        List<EvidenceFile> evidenceFiles = evidenceRepo.findBySourceTypeAndSourceId("obligation", obligationId);
        Map<Integer, String> userNameById = userRepo.findByIsActiveTrue().stream()
            .collect(Collectors.toMap(User::getUserId, User::getFullName, (a, b) -> a));
        List<ObligationDetailView.EvidenceItem> evidence = evidenceFiles.stream()
            .map(ef -> ObligationDetailView.EvidenceItem.builder()
                .fileId(ef.getFileId()).originalName(ef.getOriginalName())
                .mimeType(ef.getMimeType()).fileSize(ef.getFileSize())
                .description(ef.getDescription())
                .uploadedByUserId(ef.getUploadedByUserId())
                .uploadedByName(ef.getUploadedByUserId() != null ? userNameById.get(ef.getUploadedByUserId()) : null)
                .createdAt(ef.getCreatedAt())
                .downloadUrl("/api/v1/evidence/" + ef.getFileId() + "/download")
                .build())
            .toList();

        List<ObligationDetailView.HistoryItem> historyItems = history
            .findByObligationIdOrderByChangedAtDesc(obligationId).stream()
            .map(h -> ObligationDetailView.HistoryItem.builder()
                .classificationVersion(h.getClassificationVersion())
                .applicability(h.getApplicability()).tenantRiskRating(h.getTenantRiskRating())
                                .changeReason(h.getChangeReason()).changedByUserId(h.getChangedByUserId())
                .changedByName(h.getChangedByUserId() != null ? userNameById.get(h.getChangedByUserId()) : null)
                .changedAt(h.getChangedAt()).build())
            .toList();

        List<ObligationDetailView.SanctionItem> sanctions;
        List<Long> linkedSanctionIds = obligationSanctionRepo.findLinkedSanctionIds(obligationId);
        if (linkedSanctionIds != null && !linkedSanctionIds.isEmpty()) {
            sanctions = toDetailSanctionItems(sanctionRepo.findAllById(linkedSanctionIds));
        } else {
            sanctions = ob.getInstrumentId() != null
                ? toDetailSanctionItems(sanctionRepo.findByInstrumentId(ob.getInstrumentId()))
                : null;
        }

        RequirementSummary detailSummary = requirementService.summaries(List.of(ob.getObligationId())).get(ob.getObligationId());

        ObligationResidual.Result residual = c == null ? null : ObligationResidual.compute(
            c.getImpactRating(), c.getLikelihoodRating(),
            c.getLinkedControlIds() == null ? List.of() : c.getLinkedControlIds(),
            complianceResults(c.getLinkedControlIds() == null ? List.of() : c.getLinkedControlIds()),
            complianceSettings.residualRule());

        return ObligationDetailView.builder()
            .obligationId(ob.getObligationId())
            .obligationNumber(ob.getObligationNumber())
            .name(ob.getName())
            .title(ob.getTitle())
            .description(ob.getDescription())
            .plainEnglishStatement(ob.getPlainEnglishStatement())
            .sectionReference(ob.getSectionReference())
            .areaOfFocus(ob.getAreaOfFocus())
            .obligationType(ob.getObligationType())
            .recurringDeadlineType(ob.getRecurringDeadlineType())
            .actName(ob.getActName())
            .regulationId(ob.getRegulationId())
            .effectiveDate(ob.getEffectiveDate())
            .instrumentId(ob.getInstrumentId())
            .sourceTitle(d != null ? d.getSourceTitle() : null)
            .regulatorAbbreviation(d != null ? d.getRegulatorAbbreviation() : regulatorAbbrev(tr))
            .regulatorName(d != null ? d.getRegulatorName() : (tr != null ? tr.getName() : null))
            .tenantRegulatorId(ob.getTenantRegulatorId())
            .pdfUrl(d != null ? d.getPdfUrl() : null)
            .applicability(c != null ? c.getApplicability() : null)
            .applicabilityReasoning(c != null ? c.getApplicabilityReasoning() : null)
            .tenantRiskRating(c != null ? c.getTenantRiskRating() : null)
            .riskJustification(c != null ? c.getRiskJustification() : null)
            .riskType(c != null ? c.getRiskType() : null)
            .impactRating(c != null ? c.getImpactRating() : null)
            .impactJustification(c != null ? c.getImpactJustification() : null)
            .likelihoodRating(c != null ? c.getLikelihoodRating() : null)
            .likelihoodJustification(c != null ? c.getLikelihoodJustification() : null)
            .inherentRiskRating(c != null ? c.getInherentRiskRating() : null)
            .inherentLikelihood(ob.getInherentLikelihood())
            .inherentImpact(ob.getInherentImpact())
            .riskDescription(ob.getRiskDescription())
            .residualRiskRating(residual != null ? residual.band() : null)
            .residualLikelihood(residual != null ? residual.likelihood() : null)
            .residualImpact(residual != null ? residual.impact() : null)
            .residualReason(residual != null ? residual.reason() : null)
            .linkedControlIds(linkedControlIds)
            .linkedReturnIds(returnIds)
            .assignedOwnerUserId(c != null ? c.getAssignedOwnerUserId() : null)
            .assignedOwnerId(c != null ? c.getAssignedOwnerId() : null)
            .assignedTeamId(c != null ? c.getAssignedTeamId() : null)
            .assignedDepartmentId(c != null ? c.getAssignedDepartmentId() : null)
            .assignedOwnerName(ownerNameOrTeam(c))
                .assignedOwnerId(c != null ? c.getAssignedOwnerId() : null)
                .assignedOwnerUserId(c != null ? c.getAssignedOwnerUserId() : null)
            .controlOwner(ob.getControlOwner())
            .assignedDepartment(c != null ? c.getAssignedDepartment() : null)
                        .status(c != null ? c.getStatus() : ob.getStatus())
            .active(ob.isActive())
            .classificationVersion(c != null ? c.getClassificationVersion() : null)
            .classifiedAt(c != null ? c.getClassifiedAt() : null)
            .classifiedByName(c != null && c.getClassifiedByUserId() != null ? userNameById.get(c.getClassifiedByUserId()) : null)
            .linkedControls(controls)
            .linkedReturns(returns)
            .evidence(evidence)
            .history(historyItems)
            .sanctions(sanctions)
            .complianceState(detailSummary.getState())
            .hasGap(detailSummary.isHasGap())
            .requirementCount(detailSummary.getRequirementCount())
            .gapRequirementCount(detailSummary.getGapCount())
            .build();
    }

    @Transactional
    public void linkReturns(Long obligationId, List<Long> returnIds, Integer userId) {
        if (!obligationRepo.existsById(obligationId))
            throw ApiException.notFound("Obligation not found: " + obligationId);
        Set<Long> wanted = returnIds == null ? Set.of()
            : returnIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!wanted.isEmpty()) {
            // One query for the whole set; a bad id would otherwise fail on the FK as a 500.
            Set<Long> found = returnRepo.findAllById(wanted).stream()
                .map(RegulatoryReturn::getReturnId).collect(Collectors.toSet());
            for (Long rid : wanted)
                if (!found.contains(rid)) throw ApiException.badRequest("Return not found: " + rid);
        }
        obligationRepo.deleteReturnLinks(obligationId);
        if (!wanted.isEmpty()) {
            for (Long rid : wanted) {
                obligationRepo.insertReturnLink(obligationId, rid);
            }
        }
        audit.log(userId, "link_returns", "obligation", obligationId,
            java.util.Collections.singletonMap("returnIds", returnIds));
    }

    @Transactional
    public void linkSanctions(Long obligationId, List<Long> sanctionIds, Integer userId) {
        if (!obligationRepo.existsById(obligationId)) {
            throw ApiException.notFound("Obligation not found: " + obligationId);
        }
        Set<Long> wanted = sanctionIds == null ? Set.of()
            : sanctionIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!wanted.isEmpty()) {
            // One query for the whole set; a bad id would otherwise fail on the FK as a 500.
            Set<Long> found = sanctionRepo.findAllById(wanted).stream()
                .map(RegulatorySanction::getSanctionId).collect(Collectors.toSet());
            for (Long sid : wanted) {
                if (!found.contains(sid)) {
                    throw ApiException.badRequest("Sanction not found: " + sid);
                }
            }
        }
        obligationSanctionRepo.deleteByObligationId(obligationId);
        if (!wanted.isEmpty()) {
            for (Long sid : wanted) {
                obligationSanctionRepo.insertSanctionLink(obligationId, sid);
            }
        }
        audit.log(userId, "link_sanctions", "obligation", obligationId,
            java.util.Collections.singletonMap("sanctionIds", sanctionIds));
    }

    // ------------------------------------------------------------------ per-concern updates (owner / risk / gap / controls)

    @Transactional
    public void assignOwner(Long obligationId, AssignOwnerRequest req, Integer userId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> new EntityNotFoundException("Obligation not found: " + obligationId));
        ObligationClassification c = loadOrCreateClassification(ob, userId);
        recordHistory(c, ob, req.getChangeReason(), userId);
        Integer previousOwnerId = c.getAssignedOwnerId();
        applyOwner(c, req.getAssignedOwnerId());
        classifications.save(c);
        audit.log(userId, "assign_owner", "obligation", obligationId,
            java.util.Collections.singletonMap("ownerId", req.getAssignedOwnerId()));
        if (req.getAssignedOwnerId() != null && !req.getAssignedOwnerId().equals(previousOwnerId)
                && isGap(obligationId)) {
            notifyGapTask(ob, c, userId);
        }
    }

    private void applyOwner(ObligationClassification c, Integer ownerId) {
        if (ownerId == null) {
            c.setAssignedOwnerId(null);
            c.setAssignedTeamId(null);
            c.setAssignedDepartmentId(null);
            c.setAssignedOwnerName(null);
            c.setAssignedDepartment(null);
            return;
        }
        Owner owner = ownerRepo.findById(ownerId)
            .orElseThrow(() -> new EntityNotFoundException("Owner not found: " + ownerId));
        if (owner.getDepartmentId() == null || owner.getTeamId() == null) {
            throw ApiException.conflict("stakeholder_not_placed",
                owner.getFullName() + " is not placed in a department and unit. Place them before assigning work.");
        }
        applyOwner(c, owner, owner.getDepartmentId() != null
            ? departmentRepo.findById(owner.getDepartmentId())
                .map(Department::getName)
                .orElse(null)
            : null);
    }

    /**
     * Copies an owner (and its pre-resolved department name) onto a classification. Callers that
     * process many rows (bulk import) resolve owners and departments once and call this directly.
     */
    public static void applyOwner(ObligationClassification c, Owner owner, String departmentName) {
        c.setAssignedOwnerId(owner.getOwnerId());
        c.setAssignedTeamId(owner.getTeamId());
        c.setAssignedDepartmentId(owner.getDepartmentId());
        c.setAssignedOwnerName(owner.getFullName());
        c.setAssignedDepartment(departmentName);
    }

    @Transactional
    public void updateRisk(Long obligationId, RiskAssessmentRequest req, Integer userId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        ObligationClassification c = loadOrCreateClassification(ob, userId);
        recordHistory(c, ob, req.getChangeReason(), userId);
        if (req.getTenantRiskRating() != null) c.setTenantRiskRating(req.getTenantRiskRating());
        if (req.getRiskJustification() != null) c.setRiskJustification(req.getRiskJustification());
        if (req.getImpactRating() != null) c.setImpactRating(req.getImpactRating());
        if (req.getImpactJustification() != null) c.setImpactJustification(req.getImpactJustification());
        if (req.getLikelihoodRating() != null) c.setLikelihoodRating(req.getLikelihoodRating());
        if (req.getLikelihoodJustification() != null) c.setLikelihoodJustification(req.getLikelihoodJustification());
        // Inherent risk is impact × likelihood — keep the obligation's inherent fields and the rating
        // in step with what was just assessed (they used to keep the seeded values). An explicit
        // risk rating in the request is an override and wins.
        if (req.getImpactRating() != null || req.getLikelihoodRating() != null) {
            String band = ObligationClassification.inherentBand(c.getImpactRating(), c.getLikelihoodRating());
            ob.setInherentImpact(c.getImpactRating());
            ob.setInherentLikelihood(c.getLikelihoodRating());
            if (band != null) {
                ob.setInherentRiskRating(band);
                if (req.getTenantRiskRating() == null) c.setTenantRiskRating(band);
            }
            obligationRepo.save(ob);
            evictRegisterCache();
        }
        classifications.save(c);
        audit.log(userId, "update_risk", "obligation", obligationId,
            java.util.Collections.singletonMap("tenantRiskRating", req.getTenantRiskRating()));
    }

    @Transactional
    public void linkControls(Long obligationId, LinkControlsRequest req, Integer userId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        ObligationClassification c = loadOrCreateClassification(ob, userId);
        recordHistory(c, ob, req.getChangeReason(), userId);
        List<Integer> selected = req.getLinkedControlIds() == null
            ? List.of() : new ArrayList<>(new LinkedHashSet<>(req.getLinkedControlIds()));
        requirementService.applyObligationControls(obligationId, req.getRequirementIds(), selected);
        c = classifications.findByObligationId(obligationId).orElse(c);
        if (!selected.isEmpty()) autoCloseGapFindings(obligationId, userId);
        audit.log(userId, "link_controls", "obligation", obligationId,
            Map.of("linkedControlIds", c.getLinkedControlIds() == null ? List.of() : c.getLinkedControlIds()));
    }

    /** Closes any open gap finding on an obligation that now has at least one linked control. */
    private void autoCloseGapFindings(Long obligationId, Integer userId) {
        List<Finding> open = findingRepo.findByLinkedObligationIdIn(List.of(obligationId)).stream()
            .filter(f -> WorkflowStatus.FINDING_TYPE_GAP.equals(f.getFindingType()))
            .filter(f -> !WorkflowStatus.FINDING_CLOSED.equals(f.getStatus()))
            .toList();
        if (open.isEmpty()) return;
        Instant now = Instant.now();
        for (Finding f : open) {
            f.setStatus(WorkflowStatus.FINDING_CLOSED);
            f.setClosedAt(now);
            f.setSignedOffAt(now);
            findingRepo.save(f);
            audit.log(userId, "finding_auto_closed", "finding", f.getFindingId(),
                Map.of("reason", "control_linked", "obligationId", obligationId));
        }
    }

    private ObligationClassification loadOrCreateClassification(Obligation ob, Integer userId) {
        ObligationClassification c = classifications.findByObligationId(ob.getObligationId())
            .orElse(ObligationClassification.builder()
                .instrumentId(ob.getInstrumentId())
                .obligationId(ob.getObligationId())
                .status("active")
                .classificationVersion(1)
                .applicability("applicable")
                .classifiedByUserId(userId)
                .classifiedAt(Instant.now())
                .build());
        return c;
    }

    private void recordHistory(ObligationClassification c, Obligation ob, String changeReason, Integer userId) {
        if (c.getClassificationId() == null) return;
        history.save(ClassificationHistory.builder()
            .instrumentId(ob.getInstrumentId()).obligationId(ob.getObligationId())
            .classificationVersion(c.getClassificationVersion())
            .applicability(c.getApplicability()).tenantRiskRating(c.getTenantRiskRating())
                        .changeReason(changeReason).changedByUserId(userId).build());
        c.setClassificationVersion(c.getClassificationVersion() + 1);
    }

    // ------------------------------------------------------------------ legacy instrument-level (inbox + api)

    public ObligationDetailResponse getDetail(Long instrumentId) {
        ObligationClassification c = classifications.findByInstrumentId(instrumentId)
            .orElseThrow(() -> ApiException.notFound("No classification found for instrument: " + instrumentId));
        PlatformInstrumentDetail d = platform.getInstrumentDetail(instrumentId);

        List<ObligationDetailResponse.ObligationItem> obligationItems = Collections.emptyList();
        if (c.getObligationId() != null) {
            var localObligations = obligationRepo.findByInstrumentId(instrumentId);
            obligationItems = localObligations.stream()
                .map(o -> ObligationDetailResponse.ObligationItem.builder()
                    .obligationId(o.getObligationId())
                    .obligationNumber(o.getObligationNumber())
                    .description(o.getDescription())
                    .plainEnglishStatement(o.getPlainEnglishStatement())
                    .sectionReference(o.getSectionReference())
                    .obligationType(o.getObligationType())
                    .areaOfFocus(o.getAreaOfFocus())
                    .effectiveDate(o.getEffectiveDate())
                    .status(o.getStatus())
                    .build())
                .toList();
        }

        List<ObligationDetailResponse.HistoryItem> historyItems = history
            .findByInstrumentIdOrderByChangedAtDesc(instrumentId).stream()
            .map(h -> ObligationDetailResponse.HistoryItem.builder()
                .classificationVersion(h.getClassificationVersion())
                .applicability(h.getApplicability())
                .tenantRiskRating(h.getTenantRiskRating())
                .assignedOwnerUserId(h.getAssignedOwnerUserId())
                                .changeReason(h.getChangeReason())
                .changedByUserId(h.getChangedByUserId())
                .changedAt(h.getChangedAt())
                .build())
            .toList();

        return ObligationDetailResponse.builder()
            .instrumentId(c.getInstrumentId())
            .sourceTitle(d != null ? d.getSourceTitle() : null)
            .regulatorAbbreviation(d != null ? d.getRegulatorAbbreviation() : null)
            .regulatorName(d != null ? d.getRegulatorName() : null)
            .documentType(d != null ? d.getNature() : null)
            .platformRiskRating(d != null ? d.getRiskRating() : null)
            .aiSummary(d != null ? d.getAiSummary() : null)
            .dateIssued(d != null ? d.getDateIssued() : null)
            .effectiveDate(d != null ? d.getDateCommencement() : null)
            .publishedAt(d != null ? d.getPublishedAt() : null)
            .pdfUrl(d != null ? d.getPdfUrl() : null)
            .applicability(c.getApplicability())
            .applicabilityReasoning(c.getApplicabilityReasoning())
            .tenantRiskRating(c.getTenantRiskRating())
            .riskJustification(c.getRiskJustification())
            .riskType(c.getRiskType())
            .impactRating(c.getImpactRating())
            .impactJustification(c.getImpactJustification())
            .likelihoodRating(c.getLikelihoodRating())
            .likelihoodJustification(c.getLikelihoodJustification())
            .inherentRiskRating(c.getInherentRiskRating())
            .residualRiskRating(c.getResidualRiskRating())
            .assignedOwnerUserId(c.getAssignedOwnerUserId())
            .assignedOwnerName(ownerNameOrTeam(c))
            .assignedDepartment(c.getAssignedDepartment())
            .linkedControlIds(c.getLinkedControlIds())
                        .status(c.getStatus())
            .classificationVersion(c.getClassificationVersion())
            .classifiedByUserId(c.getClassifiedByUserId())
            .classifiedAt(c.getClassifiedAt())
            .updatedAt(c.getUpdatedAt())
            .obligations(obligationItems)
            .history(historyItems)
            .build();
    }

    public Page<InboxItemResponse> getInbox(Pageable p) {
        Page<ObligationClassification> page = classifications.findByStatus("unclassified", p);
        List<InboxItemResponse> items = page.getContent().stream()
            .map(this::toInboxItem)
            .filter(Objects::nonNull)
            .toList();
        return new PageImpl<>(items, p, page.getTotalElements());
    }

    private InboxItemResponse toInboxItem(ObligationClassification c) {
        PlatformInstrumentDetail d = platform.getInstrumentDetail(c.getInstrumentId());
        if (d == null) return toInboxItemFallback(c);
        return InboxItemResponse.builder()
            .instrumentId(c.getInstrumentId()).obligationId(c.getObligationId())
            .sourceTitle(d.getSourceTitle()).regulatorAbbreviation(d.getRegulatorAbbreviation())
            .regulatorName(d.getRegulatorName()).documentType(d.getNature())
            .platformRiskRating(d.getRiskRating()).aiSummary(d.getAiSummary())
            .dateIssued(d.getDateIssued()).publishedAt(d.getPublishedAt())
            .pdfUrl(d.getPdfUrl()).status(c.getStatus())
            .obligationCount(d.getObligations() != null ? d.getObligations().size() : 0)
            .penaltySummary(d.getSanctions() != null && !d.getSanctions().isEmpty()
                ? "\u20A6" + d.getSanctions().get(0).getAmountNaira() + " penalty" : null)
            .pdfOcrText(d.getPdfOcrText())
            .applicability(c.getApplicability()).applicabilityReasoning(c.getApplicabilityReasoning())
            .tenantRiskRating(c.getTenantRiskRating()).riskJustification(c.getRiskJustification())
            .riskType(c.getRiskType()).impactRating(c.getImpactRating())
            .impactJustification(c.getImpactJustification()).likelihoodRating(c.getLikelihoodRating())
            .likelihoodJustification(c.getLikelihoodJustification()).inherentRiskRating(c.getInherentRiskRating())
            .residualRiskRating(c.getResidualRiskRating())
            .assignedOwnerUserId(c.getAssignedOwnerUserId()).assignedOwnerName(ownerNameOrTeam(c))
            .assignedDepartment(c.getAssignedDepartment()).linkedControlIds(c.getLinkedControlIds())
                        .classificationVersion(c.getClassificationVersion())
            .classifiedAt(c.getClassifiedAt()).updatedAt(c.getUpdatedAt()).build();
    }

    private InboxItemResponse toInboxItemFallback(ObligationClassification c) {
        return InboxItemResponse.builder()
            .instrumentId(c.getInstrumentId()).obligationId(c.getObligationId())
            .sourceTitle("Instrument " + c.getInstrumentId()).status(c.getStatus())
            .applicability(c.getApplicability()).build();
    }

    @Transactional
    public ObligationClassificationDto classify(Long obligationId, ClassifyObligationRequest req, Integer userId) {
        Obligation ob = obligationRepo.findById(obligationId)
            .orElseThrow(() -> ApiException.notFound("Obligation not found: " + obligationId));
        ObligationClassification c = classifications.findByObligationId(obligationId)
            .orElse(ObligationClassification.builder()
                .instrumentId(ob.getInstrumentId())
                .obligationId(obligationId)
                .build());
        if (c.getClassificationId() != null) {
            history.save(ClassificationHistory.builder()
                .instrumentId(ob.getInstrumentId()).obligationId(obligationId)
                .classificationVersion(c.getClassificationVersion())
                .applicability(c.getApplicability()).tenantRiskRating(c.getTenantRiskRating())
                                .changeReason(req.getChangeReason()).changedByUserId(userId).build());
            c.setClassificationVersion(c.getClassificationVersion() + 1);
        }
        if (req.getApplicability() != null) c.setApplicability(req.getApplicability());
        if (req.getApplicabilityReasoning() != null) c.setApplicabilityReasoning(req.getApplicabilityReasoning());
        if (req.getTenantRiskRating() != null) c.setTenantRiskRating(req.getTenantRiskRating());
        if (req.getRiskJustification() != null) c.setRiskJustification(req.getRiskJustification());
        if (req.getRiskType() != null) c.setRiskType(req.getRiskType());
        if (req.getImpactRating() != null) c.setImpactRating(req.getImpactRating());
        if (req.getImpactJustification() != null) c.setImpactJustification(req.getImpactJustification());
        if (req.getLikelihoodRating() != null) c.setLikelihoodRating(req.getLikelihoodRating());
        if (req.getLikelihoodJustification() != null) c.setLikelihoodJustification(req.getLikelihoodJustification());
        if (req.getAssignedOwnerUserId() != null) c.setAssignedOwnerUserId(req.getAssignedOwnerUserId());
        if (req.getAssignedOwnerName() != null) c.setAssignedOwnerName(req.getAssignedOwnerName());
        if (req.getAssignedDepartment() != null) c.setAssignedDepartment(req.getAssignedDepartment());
        c.setClassifiedByUserId(userId);
        c.setClassifiedAt(Instant.now());
        c.setStatus("active");
        ObligationClassification saved = classifications.save(c);
        if (req.getLinkedControlIds() != null) {
            List<Integer> selected = new ArrayList<>(new LinkedHashSet<>(req.getLinkedControlIds()));
            requirementService.applyObligationControls(obligationId, selected);
            if (!selected.isEmpty()) autoCloseGapFindings(obligationId, userId);
            saved = classifications.findByObligationId(obligationId).orElse(saved);
        }
        if (req.getLinkedReturnIds() != null) {
            Long targetObligation = req.getLinkedObligationId() != null
                ? req.getLinkedObligationId() : obligationId;
            linkReturns(targetObligation, req.getLinkedReturnIds(), userId);
        }
        audit.log(userId, "classify_obligation", "obligation", obligationId, Map.of("applicability", req.getApplicability()));
        return toDto(saved);
    }

    public List<?> getHistory(Long instrumentId) {
        return history.findByInstrumentIdOrderByChangedAtDesc(instrumentId);
    }

    private ObligationClassificationDto toDto(ObligationClassification c) {
        return ObligationClassificationDto.builder()
            .instrumentId(c.getInstrumentId()).obligationId(c.getObligationId()).applicability(c.getApplicability())
            .applicabilityReasoning(c.getApplicabilityReasoning())
            .tenantRiskRating(c.getTenantRiskRating()).riskJustification(c.getRiskJustification())
            .riskType(c.getRiskType()).impactRating(c.getImpactRating())
            .impactJustification(c.getImpactJustification())
            .likelihoodRating(c.getLikelihoodRating()).likelihoodJustification(c.getLikelihoodJustification())
            .inherentRiskRating(c.getInherentRiskRating()).residualRiskRating(c.getResidualRiskRating())
            .assignedOwnerUserId(c.getAssignedOwnerUserId()).assignedOwnerName(ownerNameOrTeam(c))
            .assignedDepartment(c.getAssignedDepartment())
            .linkedControlIds(c.getLinkedControlIds())            .status(c.getStatus()).classificationVersion(c.getClassificationVersion())
            .classifiedAt(c.getClassifiedAt()).updatedAt(c.getUpdatedAt()).build();
    }
}
