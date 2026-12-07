package com.atheris.compliance.tenant.backend.modules.screening.service;

import com.atheris.compliance.tenant.backend.modules.screening.entity.MonitoredEntity;
import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningListEntry;
import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningMatch;
import com.atheris.compliance.tenant.backend.modules.screening.repository.MonitoredEntityRepository;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningListEntryRepository;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningMatchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScreeningReScreenService {

    private final MonitoredEntityRepository monitored;
    private final ScreeningListEntryRepository entries;
    private final ScreeningMatchRepository matches;

    @Transactional
    public void reScreenAll(String datasetCode, String datasetVersion) {
        List<MonitoredEntity> active = monitored.findByStatus(MonitoredEntity.STATUS_MONITORED);
        for (MonitoredEntity entity : active) {
            reScreenEntity(entity, datasetCode, datasetVersion);
        }
    }

    @Transactional
    public int reScreenEntity(MonitoredEntity entity, String datasetCode, String datasetVersion) {
        int created = 0;
        for (ScreeningListEntry entry : candidates(entity)) {
            if (matches.findByMonitoredEntityIdAndDatasetCodeAndExternalId(
                    entity.getEntityId(), entry.getDatasetCode(), entry.getExternalId()).isPresent()) {
                continue;
            }
            matches.save(ScreeningMatch.builder()
                .monitoredEntityId(entity.getEntityId())
                .datasetCode(entry.getDatasetCode())
                .externalId(entry.getExternalId())
                .matchedName(entry.getName())
                .schemaType(entry.getSchemaType())
                .datasetVersion(entry.getDatasetVersion() != null ? entry.getDatasetVersion() : datasetVersion)
                .disposition(ScreeningMatch.DISPOSITION_UNRESOLVED)
                .build());
            created++;
        }
        entity.setLastScreenedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        monitored.save(entity);
        return created;
    }

    public List<ScreeningListEntry> candidates(MonitoredEntity entity) {
        Map<Long, ScreeningListEntry> byId = new LinkedHashMap<>();
        for (String name : namesOf(entity)) {
            if (name == null || name.isBlank()) continue;
            for (ScreeningListEntry e : entries.findByNameIgnoreCase(name)) byId.put(e.getEntryId(), e);
            if (name.length() >= 4) {
                for (ScreeningListEntry e : entries.findByNameContainingIgnoreCase(name)) byId.put(e.getEntryId(), e);
            }
        }
        List<ScreeningListEntry> out = new ArrayList<>(byId.values());
        out.removeIf(e -> !nameOverlaps(entity, e));
        return out;
    }

    private boolean nameOverlaps(MonitoredEntity entity, ScreeningListEntry entry) {
        List<String> names = namesOf(entity);
        List<String> targets = new ArrayList<>();
        if (entry.getName() != null) targets.add(entry.getName());
        if (entry.getCaption() != null) targets.add(entry.getCaption());
        if (entry.getAliases() != null) targets.addAll(entry.getAliases());
        for (String n : names) {
            String a = norm(n);
            if (a.isBlank()) continue;
            for (String t : targets) {
                String b = norm(t);
                if (b.isBlank()) continue;
                if (b.equals(a) || b.contains(a) || a.contains(b)) return true;
            }
        }
        return false;
    }

    private List<String> namesOf(MonitoredEntity entity) {
        List<String> names = new ArrayList<>();
        if (entity.getName() != null) names.add(entity.getName());
        if (entity.getAliases() != null) names.addAll(entity.getAliases());
        return names;
    }

    private String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }
}
