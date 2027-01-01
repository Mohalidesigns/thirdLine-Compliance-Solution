package com.atheris.compliance.tenant.backend.modules.sources.service;

import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.controls.entity.Control;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlRepository;
import com.atheris.compliance.tenant.backend.modules.controls.repository.ControlThemeRepository;
import com.atheris.compliance.tenant.backend.modules.obligations.entity.Obligation;
import com.atheris.compliance.tenant.backend.modules.obligations.entity.ObligationClassification;
import com.atheris.compliance.tenant.backend.modules.obligations.repository.ObligationClassificationRepository;
import com.atheris.compliance.tenant.backend.modules.obligations.repository.ObligationRepository;
import com.atheris.compliance.tenant.backend.modules.requirements.dto.RequirementSummary;
import com.atheris.compliance.tenant.backend.modules.requirements.service.RequirementService;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceDto;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceListItem;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceRequest;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceStatsDto;
import com.atheris.compliance.tenant.backend.modules.sources.entity.ComplianceSource;
import com.atheris.compliance.tenant.backend.modules.sources.entity.SourceControl;
import com.atheris.compliance.tenant.backend.modules.sources.repository.ComplianceSourceRepository;
import com.atheris.compliance.tenant.backend.modules.sources.repository.SourceControlRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ComplianceSourceService {

    public static final String KIND_STANDARD = "STANDARD";
    public static final String KIND_POLICY = "INTERNAL_POLICY";
    public static final String KIND_PROCESS = "PROCESS";
    public static final List<String> KINDS = List.of(KIND_STANDARD, KIND_POLICY, KIND_PROCESS);

    private final ComplianceSourceRepository sources;
    private final SourceControlRepository sourceControls;
    private final ObligationRepository obligations;
    private final ObligationClassificationRepository classifications;
    private final ControlRepository controls;
    private final ControlThemeRepository themesRepo;
    private final RequirementService requirements;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Page<ComplianceSourceListItem> list(String kind, String q, Pageable p) {
        Specification<ComplianceSource> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (kind != null && !kind.isBlank() && !"All".equalsIgnoreCase(kind)) ps.add(cb.equal(root.get("kind"), kind));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.or(
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("code"), "")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("issuer"), "")), like)));
            }
            return ps.isEmpty() ? cb.conjunction() : cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable sorted = PageRequest.of(Math.max(p.getPageNumber(), 0), Math.min(Math.max(p.getPageSize(), 1), 200),
            Sort.by(Sort.Direction.ASC, "name"));
        Page<ComplianceSource> page = sources.findAll(spec, sorted);
        Map<Long, String> themes = dominantThemes(page.getContent());
        return page.map(s -> toItem(s, themes.get(s.getSourceId())));
    }

    private Map<Long, String> dominantThemes(List<ComplianceSource> page) {
        if (page.isEmpty()) return Map.of();
        List<Long> sourceIds = page.stream().map(ComplianceSource::getSourceId).toList();
        Map<Long, List<Integer>> controlIdsBySource = new HashMap<>();
        Set<Integer> allControlIds = new HashSet<>();
        for (SourceControl sc : sourceControls.findBySourceIdIn(sourceIds)) {
            controlIdsBySource.computeIfAbsent(sc.getSourceId(), k -> new ArrayList<>()).add(sc.getControlId());
            allControlIds.add(sc.getControlId());
        }
        if (allControlIds.isEmpty()) return Map.of();
        Map<Integer, Integer> themeByControl = new HashMap<>();
        for (Control c : controls.findAllById(allControlIds)) {
            if (c.getControlThemeId() != null) themeByControl.put(c.getControlId(), c.getControlThemeId());
        }
        Set<Integer> themeIds = new HashSet<>(themeByControl.values());
        if (themeIds.isEmpty()) return Map.of();
        Map<Integer, String> themeNames = new HashMap<>();
        for (var t : themesRepo.findAllById(themeIds)) themeNames.put(t.getThemeId(), t.getName());
        Map<Long, String> out = new HashMap<>();
        for (Map.Entry<Long, List<Integer>> e : controlIdsBySource.entrySet()) {
            Map<Integer, Long> counts = new HashMap<>();
            for (Integer cid : e.getValue()) {
                Integer tid = themeByControl.get(cid);
                if (tid != null) counts.merge(tid, 1L, Long::sum);
            }
            Integer top = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
            String name = top == null ? null : themeNames.get(top);
            if (name != null) out.put(e.getKey(), name);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public ComplianceSourceStatsDto stats() {
        List<ComplianceSource> all = sources.findAll();
        Map<String, Long> byKind = new LinkedHashMap<>();
        for (String k : KINDS) byKind.put(k, 0L);
        for (ComplianceSource s : all) byKind.merge(s.getKind(), 1L, Long::sum);
        return ComplianceSourceStatsDto.builder().total(all.size()).byKind(byKind).kinds(KINDS).build();
    }

    @Transactional(readOnly = true)
    public ComplianceSourceDto detail(Long id) {
        ComplianceSource s = sources.findById(id)
            .orElseThrow(() -> ApiException.notFound("Source not found: " + id));
        List<Obligation> obls = obligationsOf(s);
        Map<Long, String> states = obligationStates(obls);
        List<ComplianceSourceDto.ObligationRef> obligationRefs = new ArrayList<>();
        for (Obligation o : obls) {
            obligationRefs.add(ComplianceSourceDto.ObligationRef.builder()
                .obligationId(o.getObligationId()).title(o.getTitle())
                .sectionReference(o.getSectionReference()).obligationNumber(o.getObligationNumber())
                .complianceState(states.get(o.getObligationId())).build());
        }
        Set<Integer> directIds = new HashSet<>();
        for (SourceControl sc : sourceControls.findBySourceId(id)) directIds.add(sc.getControlId());
        Set<Integer> obligationControlIds = controlIdsViaObligations(obls);
        obligationControlIds.removeAll(directIds);
        Set<Integer> allIds = new HashSet<>(directIds);
        allIds.addAll(obligationControlIds);
        Map<Integer, Control> byId = new HashMap<>();
        for (Control c : controls.findAllById(allIds)) byId.put(c.getControlId(), c);
        return baseDto(s)
            .description(s.getDescription())
            .sourceUrl(s.getSourceUrl())
            .obligations(obligationRefs)
            .directControls(controlRefs(directIds, byId))
            .obligationControls(controlRefs(obligationControlIds, byId))
            .obligationCount(obls.size())
            .controlCount(allIds.size())
            .build();
    }

    @Transactional
    public ComplianceSourceDto create(ComplianceSourceRequest req, Integer userId) {
        String kind = req.getKind() == null ? "" : req.getKind().trim().toUpperCase();
        if (!KINDS.contains(kind)) throw ApiException.badRequest("invalid_kind", "Kind must be one of " + KINDS);
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isBlank()) throw ApiException.badRequest("name_required", "Name is required");
        ComplianceSource s = sources.save(ComplianceSource.builder()
            .kind(kind)
            .code(trim(req.getCode()))
            .name(name)
            .description(req.getDescription())
            .issuer(req.getIssuer())
            .jurisdiction(req.getJurisdiction())
            .versionLabel(req.getVersionLabel())
            .sourceUrl(req.getSourceUrl())
            .isInternal(true)
            .status(req.getStatus() == null || req.getStatus().isBlank() ? "Active" : req.getStatus())
            .createdByUserId(userId)
            .build());
        if (req.getControlIds() != null) replaceControls(s.getSourceId(), req.getControlIds());
        audit.logCurrentUser("compliance_source_created", "compliance_source", s.getSourceId(),
            Map.of("kind", kind, "name", name));
        return detail(s.getSourceId());
    }

    @Transactional
    public ComplianceSourceDto update(Long id, ComplianceSourceRequest req) {
        ComplianceSource s = sources.findById(id)
            .orElseThrow(() -> ApiException.notFound("Source not found: " + id));
        if (req.getName() != null && !req.getName().trim().isBlank()) s.setName(req.getName().trim());
        if (req.getCode() != null) s.setCode(trim(req.getCode()));
        if (req.getDescription() != null) s.setDescription(req.getDescription());
        if (req.getIssuer() != null) s.setIssuer(req.getIssuer());
        if (req.getJurisdiction() != null) s.setJurisdiction(req.getJurisdiction());
        if (req.getVersionLabel() != null) s.setVersionLabel(req.getVersionLabel());
        if (req.getSourceUrl() != null) s.setSourceUrl(req.getSourceUrl());
        if (req.getStatus() != null && !req.getStatus().isBlank()) s.setStatus(req.getStatus());
        sources.save(s);
        if (req.getControlIds() != null) replaceControls(id, req.getControlIds());
        audit.logCurrentUser("compliance_source_updated", "compliance_source", id, Map.of("kind", s.getKind()));
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        ComplianceSource s = sources.findById(id)
            .orElseThrow(() -> ApiException.notFound("Source not found: " + id));
        sourceControls.deleteBySourceId(id);
        sources.delete(s);
        audit.logCurrentUser("compliance_source_deleted", "compliance_source", id, Map.of("kind", s.getKind()));
    }

    // ── helpers ──

    private void replaceControls(Long sourceId, List<Integer> controlIds) {
        sourceControls.deleteBySourceId(sourceId);
        if (controlIds == null || controlIds.isEmpty()) return;
        Set<Integer> existing = new HashSet<>();
        for (Control c : controls.findAllById(controlIds)) existing.add(c.getControlId());
        Set<Integer> seen = new HashSet<>();
        List<SourceControl> rows = new ArrayList<>();
        for (Integer cid : controlIds) {
            if (cid == null || !existing.contains(cid) || !seen.add(cid)) continue;
            rows.add(SourceControl.builder().sourceId(sourceId).controlId(cid).build());
        }
        if (!rows.isEmpty()) sourceControls.saveAll(rows);
    }

    private List<Obligation> obligationsOf(ComplianceSource s) {
        return obligations.findBySourceRefId(s.getSourceId());
    }

    private Map<Long, String> obligationStates(List<Obligation> obls) {
        if (obls.isEmpty()) return Map.of();
        List<Long> ids = obls.stream().map(Obligation::getObligationId).toList();
        Map<Long, String> out = new HashMap<>();
        Map<Long, RequirementSummary> summaries = requirements.summaries(ids);
        for (Long id : ids) {
            RequirementSummary summary = summaries.get(id);
            out.put(id, summary == null ? null : summary.getState());
        }
        return out;
    }

    private Set<Integer> controlIdsViaObligations(List<Obligation> obls) {
        if (obls.isEmpty()) return new HashSet<>();
        List<Long> ids = obls.stream().map(Obligation::getObligationId).toList();
        Set<Integer> out = new HashSet<>();
        for (ObligationClassification c : classifications.findByObligationIdIn(ids)) {
            if (c.getLinkedControlIds() != null) out.addAll(c.getLinkedControlIds());
        }
        return out;
    }

    private List<ComplianceSourceDto.ControlRef> controlRefs(Set<Integer> ids, Map<Integer, Control> byId) {
        List<ComplianceSourceDto.ControlRef> out = new ArrayList<>();
        for (Integer id : ids) {
            Control c = byId.get(id);
            if (c == null) continue;
            out.add(ComplianceSourceDto.ControlRef.builder()
                .controlId(c.getControlId()).controlNumber(c.getControlNumber())
                .name(c.getName()).status(c.getStatus()).build());
        }
        return out;
    }

    private ComplianceSourceListItem toItem(ComplianceSource s, String theme) {
        List<Obligation> obls = obligationsOf(s);
        Set<Integer> controlIds = controlIdsViaObligations(obls);
        for (SourceControl sc : sourceControls.findBySourceId(s.getSourceId())) controlIds.add(sc.getControlId());
        return base(s).theme(theme).obligationCount(obls.size()).controlCount(controlIds.size()).build();
    }

    private ComplianceSourceListItem.ComplianceSourceListItemBuilder base(ComplianceSource s) {
        return ComplianceSourceListItem.builder()
            .sourceId(s.getSourceId()).kind(s.getKind()).code(s.getCode()).name(s.getName())
            .issuer(s.getIssuer()).jurisdiction(s.getJurisdiction()).versionLabel(s.getVersionLabel())
            .isInternal(s.getIsInternal()).status(s.getStatus());
    }

    private ComplianceSourceDto.ComplianceSourceDtoBuilder baseDto(ComplianceSource s) {
        return ComplianceSourceDto.builder()
            .sourceId(s.getSourceId()).kind(s.getKind()).code(s.getCode()).name(s.getName())
            .issuer(s.getIssuer()).jurisdiction(s.getJurisdiction()).versionLabel(s.getVersionLabel())
            .isInternal(s.getIsInternal()).status(s.getStatus());
    }

    private static String trim(String s) { return s == null ? null : s.trim(); }
}
