package com.atheris.compliance.tenant.backend.modules.screening.service;

import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.screening.dto.*;
import com.atheris.compliance.tenant.backend.modules.screening.entity.MonitoredEntity;
import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningDatasetState;
import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningListEntry;
import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningMatch;
import com.atheris.compliance.tenant.backend.modules.screening.repository.MonitoredEntityRepository;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningDatasetStateRepository;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningListEntryRepository;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningMatchRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ScreeningService {

    private final ScreeningListEntryRepository entries;
    private final MonitoredEntityRepository monitored;
    private final ScreeningMatchRepository matches;
    private final ScreeningDatasetStateRepository states;
    private final ScreeningReScreenService reScreenService;
    private final AuditService audit;

    public Page<ScreeningEntryItem> search(String q, String datasetCode, String schemaType, Pageable pageable) {
        Specification<ScreeningListEntry> spec = (root, cq, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.like(cb.coalesce(cb.lower(root.get("searchText")), ""), like));
            }
            if (datasetCode != null && !datasetCode.isBlank()) {
                ps.add(cb.equal(root.get("datasetCode"), datasetCode));
            }
            if (schemaType != null && !schemaType.isBlank()) {
                if ("ENTITY".equalsIgnoreCase(schemaType)) {
                    ps.add(cb.notEqual(root.get("schemaType"), "Person"));
                } else if ("INDIVIDUAL".equalsIgnoreCase(schemaType) || "PERSON".equalsIgnoreCase(schemaType)) {
                    ps.add(cb.equal(root.get("schemaType"), "Person"));
                } else {
                    ps.add(cb.equal(root.get("schemaType"), schemaType));
                }
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
            Sort.by(Sort.Direction.ASC, "name"));
        Map<String, String> labels = datasetLabels();
        return entries.findAll(spec, p).map(e -> toEntry(e, labels));
    }

    private Map<String, String> datasetLabels() {
        Map<String, String> m = new java.util.HashMap<>();
        for (ScreeningDatasetState s : states.findAllByOrderByDatasetCodeAsc()) {
            m.put(s.getDatasetCode(), s.getLabel());
        }
        return m;
    }

    private ScreeningEntryItem toEntry(ScreeningListEntry e, Map<String, String> labels) {
        return ScreeningEntryItem.builder()
            .entryId(e.getEntryId()).datasetCode(e.getDatasetCode())
            .datasetLabel(labels.getOrDefault(e.getDatasetCode(), e.getDatasetCode()))
            .externalId(e.getExternalId()).schemaType(e.getSchemaType())
            .name(e.getName()).caption(e.getCaption())
            .firstName(e.getFirstName()).middleName(e.getMiddleName()).lastName(e.getLastName())
            .position(e.getPosition()).title(e.getTitle())
            .registrationNumber(e.getRegistrationNumber()).incorporationDate(e.getIncorporationDate())
            .aliases(e.getAliases()).countries(e.getCountries()).nationality(e.getNationality())
            .birthDates(e.getBirthDates()).birthPlaces(e.getBirthPlaces()).addresses(e.getAddresses())
            .phoneNumbers(e.getPhoneNumbers()).identifiers(e.getIdentifiers())
            .topics(e.getTopics()).programs(e.getPrograms())
            .reason(e.getReason()).comments(e.getComments()).pressRelease(e.getPressRelease()).narrativeSummary(e.getNarrativeSummary())
            .birthCountry(e.getBirthCountry()).birthCity(e.getBirthCity()).sanctionDate(e.getSanctionDate())
            .referenceNo(e.getReferenceNo()).listingDate(e.getListingDate())
            .authority(e.getAuthority())
            .sourceUrl(e.getSourceUrl()).datasetVersion(e.getDatasetVersion())
            .build();
    }

    public ScreeningEntryItem getEntry(Long entryId) {
        ScreeningListEntry e = entries.findById(entryId).orElseThrow(() -> ApiException.notFound("Entry not found"));
        return toEntry(e, datasetLabels());
    }

    public Page<MonitoredEntityDto> listMonitored(String q, String status, Boolean matched, Pageable pageable) {
        Specification<MonitoredEntity> spec = (root, cq, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                ps.add(cb.like(cb.lower(root.get("name")), "%" + q.trim().toLowerCase() + "%"));
            }
            if (status != null && !status.isBlank()) {
                ps.add(cb.equal(root.get("status"), status));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Map<String, String> labels = datasetLabels();
        List<MonitoredEntityDto> all = new ArrayList<>();
        for (MonitoredEntity e : monitored.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"))) {
            all.add(toMonitored(e, labels));
        }
        if (Boolean.TRUE.equals(matched)) {
            all.removeIf(d -> d.getResults().isEmpty());
        }
        int pageSize = pageable.getPageSize();
        int from = Math.min(pageable.getPageNumber() * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    private MonitoredEntityDto toMonitored(MonitoredEntity e, Map<String, String> labels) {
        List<MonitoredEntityDto.ResultItem> results = new ArrayList<>();
        for (ScreeningMatch m : matches.findByMonitoredEntityId(e.getEntityId())) {
            results.add(MonitoredEntityDto.ResultItem.builder()
                .datasetCode(m.getDatasetCode())
                .datasetLabel(labels.getOrDefault(m.getDatasetCode(), m.getDatasetCode()))
                .matchedName(m.getMatchedName())
                .schemaType(m.getSchemaType())
                .build());
        }
        return MonitoredEntityDto.builder()
            .entityId(e.getEntityId()).entityType(e.getEntityType()).name(e.getName()).aliases(e.getAliases())
            .country(e.getCountry()).birthDate(e.getBirthDate()).registrationNo(e.getRegistrationNo())
            .stakeholderId(e.getStakeholderId()).notes(e.getNotes()).status(e.getStatus())
            .lastScreenedAt(e.getLastScreenedAt()).createdAt(e.getCreatedAt())
            .results(results)
            .build();
    }

    @Transactional
    public MonitoredEntityDto createMonitored(MonitoredEntityRequest req, Integer userId) {
        MonitoredEntity e = MonitoredEntity.builder()
            .entityType(req.getEntityType() == null ? MonitoredEntity.TYPE_PERSON : req.getEntityType())
            .name(req.getName().trim()).aliases(req.getAliases()).country(req.getCountry())
            .birthDate(req.getBirthDate()).registrationNo(req.getRegistrationNo())
            .stakeholderId(req.getStakeholderId()).notes(req.getNotes())
            .status(req.getStatus() == null ? MonitoredEntity.STATUS_MONITORED : req.getStatus())
            .createdByUserId(userId).build();
        e = monitored.save(e);
        reScreenService.reScreenEntity(e, null, null);
        audit.log(userId, "monitored_entity_created", "monitored_entity", e.getEntityId(), Map.of());
        return toMonitored(e, datasetLabels());
    }

    @Transactional
    public MonitoredEntityDto updateMonitored(Long id, MonitoredEntityRequest req, Integer userId) {
        MonitoredEntity e = monitored.findById(id).orElseThrow(() -> ApiException.notFound("Monitored entity not found"));
        if (req.getName() != null) e.setName(req.getName().trim());
        if (req.getEntityType() != null) e.setEntityType(req.getEntityType());
        if (req.getAliases() != null) e.setAliases(req.getAliases());
        if (req.getCountry() != null) e.setCountry(req.getCountry());
        if (req.getBirthDate() != null) e.setBirthDate(req.getBirthDate());
        if (req.getRegistrationNo() != null) e.setRegistrationNo(req.getRegistrationNo());
        if (req.getStakeholderId() != null) e.setStakeholderId(req.getStakeholderId());
        if (req.getNotes() != null) e.setNotes(req.getNotes());
        if (req.getStatus() != null) e.setStatus(req.getStatus());
        e.setUpdatedAt(Instant.now());
        e = monitored.save(e);
        reScreenService.reScreenEntity(e, null, null);
        audit.log(userId, "monitored_entity_updated", "monitored_entity", e.getEntityId(), Map.of());
        return toMonitored(e, datasetLabels());
    }

    @Transactional
    public void deleteMonitored(Long id, Integer userId) {
        MonitoredEntity e = monitored.findById(id).orElseThrow(() -> ApiException.notFound("Monitored entity not found"));
        matches.deleteByMonitoredEntityId(id);
        monitored.delete(e);
        audit.log(userId, "monitored_entity_deleted", "monitored_entity", id, Map.of());
    }

    @Transactional
    public MonitoredEntityDto reScreenEntity(Long entityId) {
        MonitoredEntity e = monitored.findById(entityId).orElseThrow(() -> ApiException.notFound("Monitored entity not found"));
        reScreenService.reScreenEntity(e, null, null);
        return toMonitored(e, datasetLabels());
    }

    public ScreeningStatsDto stats() {
        List<ScreeningStatsDto.DatasetState> ds = new ArrayList<>();
        long totalEntries = 0;
        for (ScreeningDatasetState s : states.findAllByOrderByDatasetCodeAsc()) {
            totalEntries += s.getEntryCount() == null ? 0 : s.getEntryCount();
            ds.add(ScreeningStatsDto.DatasetState.builder()
                .datasetCode(s.getDatasetCode()).label(s.getLabel()).localVersion(s.getLocalVersion())
                .entryCount(s.getEntryCount()).lastSyncedAt(s.getLastSyncedAt()).build());
        }
        return ScreeningStatsDto.builder()
            .monitoredCount(monitored.countByStatus(MonitoredEntity.STATUS_MONITORED))
            .listEntryCount(totalEntries)
            .datasets(ds)
            .build();
    }
}
