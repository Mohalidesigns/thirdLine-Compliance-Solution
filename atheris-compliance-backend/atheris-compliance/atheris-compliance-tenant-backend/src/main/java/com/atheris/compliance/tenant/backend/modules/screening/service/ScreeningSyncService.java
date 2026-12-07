package com.atheris.compliance.tenant.backend.modules.screening.service;

import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningDatasetState;
import com.atheris.compliance.tenant.backend.modules.screening.entity.ScreeningListEntry;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningDatasetStateRepository;
import com.atheris.compliance.tenant.backend.modules.screening.repository.ScreeningListEntryRepository;
import com.atheris.compliance.tenant.backend.shared.platform.client.PlatformApiClient;
import com.atheris.compliance.tenant.backend.shared.platform.dto.PlatformSanctionsSync;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScreeningSyncService {

    private final ScreeningDatasetStateRepository states;
    private final ScreeningListEntryRepository entries;
    private final PlatformApiClient platform;
    private final ScreeningReScreenService reScreenService;
    private final ObjectMapper mapper;

    @PersistenceContext
    private EntityManager em;

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private ScreeningSyncService self;

    @Value("${atheris.screening.enabled:true}")
    private boolean enabled;

    @Scheduled(fixedDelayString = "${atheris.screening.sync-interval-ms:21600000}", initialDelay = 90000)
    public void poll() {
        if (!enabled) return;
        try {
            syncAll();
        } catch (Throwable t) {
            log.warn("[Screening] sync failed: {}", t.getMessage());
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        new Thread(() -> {
            try { Thread.sleep(8000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            try { syncAll(); } catch (Throwable t) { log.warn("[Screening] startup sync failed: {}", t.getMessage()); }
        }).start();
    }

    public void syncAll() {
        List<Map<String, Object>> datasets = platform.fetchSanctionsDatasets();
        if (datasets == null) {
            log.info("[Screening] platform unavailable; sync skipped");
            return;
        }
        for (Map<String, Object> d : datasets) {
            String code = String.valueOf(d.get("code"));
            try {
                self.syncDataset(code);
            } catch (Throwable t) {
                log.warn("[Screening] dataset {} sync failed: {}", code, t.getMessage());
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void syncDataset(String datasetCode) {
        try {
            ScreeningDatasetState state = states.findByDatasetCode(datasetCode).orElseGet(() ->
                states.save(ScreeningDatasetState.builder().datasetCode(datasetCode).build()));
            String since = entries.countByDatasetCode(datasetCode) == 0 ? null : state.getLocalVersion();
            PlatformSanctionsSync sync = platform.fetchSanctionsSync(datasetCode, since);
            if (sync == null || sync.getLatestVersion() == null) return;
            boolean changed = false;
            if (sync.isFullRequired()) {
                java.util.Set<String> seen = new java.util.HashSet<>();
                for (PlatformSanctionsSync.Entry e : safe(sync.getEntries())) {
                    if (e != null && e.getExternalId() != null) seen.add(e.getExternalId());
                    saveEntry(datasetCode, e);
                }
                entries.findByDatasetCode(datasetCode).stream()
                    .filter(e -> !seen.contains(e.getExternalId()))
                    .forEach(entries::delete);
                changed = true;
                log.info("[Screening] {} full reload ({} entries)", datasetCode, safe(sync.getEntries()).size());
            } else {
                for (PlatformSanctionsSync.DeltaOp op : safe(sync.getDeltas())) {
                    if ("DEL".equals(op.getOp())) {
                        entries.findByDatasetCodeAndExternalId(datasetCode, op.getExternalId())
                            .ifPresent(entries::delete);
                    } else if (op.getEntry() != null) {
                        saveEntry(datasetCode, op.getEntry());
                    }
                    changed = true;
                }
                if (changed) log.info("[Screening] {} applied {} delta ops", datasetCode, safe(sync.getDeltas()).size());
            }
            state.setLocalVersion(sync.getLatestVersion());
            state.setLabel(labelFor(datasetCode));
            state.setEntryCount((int) entries.countByDatasetCode(datasetCode));
            state.setLastSyncedAt(Instant.now());
            state.setUpdatedAt(Instant.now());
            states.save(state);
            if (changed) reScreenService.reScreenAll(datasetCode, sync.getLatestVersion());
        } catch (Throwable t) {
            rollback();
            log.warn("[Screening] dataset {} error: {}", datasetCode, t.getMessage(), t);
        }
    }

    private void saveEntry(String datasetCode, PlatformSanctionsSync.Entry e) {
        if (e == null || e.getExternalId() == null) return;
        ScreeningListEntry entry = entries.findByDatasetCodeAndExternalId(datasetCode, e.getExternalId())
            .orElseGet(() -> ScreeningListEntry.builder().datasetCode(datasetCode).externalId(e.getExternalId()).build());
        entry.setSchemaType(e.getSchemaType());
        entry.setCaption(e.getCaption());
        entry.setName(e.getName());
        entry.setFirstName(e.getFirstName());
        entry.setMiddleName(e.getMiddleName());
        entry.setLastName(e.getLastName());
        entry.setPosition(e.getPosition());
        entry.setTitle(e.getTitle());
        entry.setRegistrationNumber(e.getRegistrationNumber());
        entry.setIncorporationDate(e.getIncorporationDate());
        entry.setAliases(e.getAliases());
        entry.setCountries(e.getCountries());
        entry.setNationality(e.getNationality());
        entry.setBirthDates(e.getBirthDates());
        entry.setBirthPlaces(e.getBirthPlaces());
        entry.setAddresses(e.getAddresses());
        entry.setPhoneNumbers(e.getPhoneNumbers());
        entry.setIdentifiers(e.getIdentifiers());
        entry.setTopics(e.getTopics());
        entry.setPrograms(e.getPrograms());
        entry.setReason(e.getReason());
        entry.setComments(e.getComments());
        entry.setPressRelease(e.getPressRelease());
        entry.setNarrativeSummary(e.getNarrativeSummary());
        entry.setBirthCountry(e.getBirthCountry());
        entry.setBirthCity(e.getBirthCity());
        entry.setSanctionDate(e.getSanctionDate());
        entry.setReferenceNo(e.getReferenceNo());
        entry.setListingDate(e.getListingDate());
        entry.setAuthority(e.getAuthority());
        entry.setSourceUrl(e.getSourceUrl());
        entry.setDatasetVersion(e.getDatasetVersion());
        entry.setSearchText(buildSearchText(e));
        entry.setUpdatedAt(Instant.now());
        entries.save(entry);
    }

    private String buildSearchText(PlatformSanctionsSync.Entry e) {
        java.util.Set<String> parts = new java.util.LinkedHashSet<>();
        if (e.getName() != null) parts.add(e.getName());
        if (e.getCaption() != null) parts.add(e.getCaption());
        if (e.getAliases() != null) parts.addAll(e.getAliases());
        return String.join(" ", parts).toLowerCase();
    }

    private String labelFor(String code) {
        return switch (code) {
            case "ng_nigsac_sanctions" -> "Nigeria Sanctions List";
            case "un_sc_sanctions" -> "UN Security Council Consolidated Sanctions";
            default -> code;
        };
    }

    private <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private void rollback() {
        try { em.clear(); } catch (Throwable ignored) {}
        try { TransactionAspectSupport.currentTransactionStatus().setRollbackOnly(); } catch (Throwable ignored) {}
    }
}
