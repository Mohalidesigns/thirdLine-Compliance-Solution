package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.NormalizedEntry;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsDataset;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsListEntry;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsSnapshot;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsDatasetRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsListEntryRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class NscSanctionsImportService {

    public static final String DATASET_CODE = "ng_nigsac_sanctions";
    private static final DateTimeFormatter VERSION_FMT =
        DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC);

    private final SanctionsDatasetRepository datasets;
    private final SanctionsListEntryRepository entries;
    private final SanctionsSnapshotRepository snapshots;
    private final NscSanctionsClient client;

    @PersistenceContext
    private EntityManager em;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int scrapeNgList() {
        SanctionsDataset ds = datasets.findByCode(DATASET_CODE).orElse(null);
        if (ds == null || !client.isEnabled()) return 0;
        try {
            List<NormalizedEntry> all = client.fetchAll();
            if (all.isEmpty()) {
                log.warn("[Sanctions] NSC scrape returned no entries; keeping existing copy");
                return (int) entries.countByDatasetId(ds.getDatasetId());
            }
            String version = "nsc-" + VERSION_FMT.format(Instant.now());
            Set<String> seen = new LinkedHashSet<>();
            for (NormalizedEntry e : all) {
                seen.add(e.getExternalId());
                saveEntry(ds.getDatasetId(), version, e);
            }
            entries.findByDatasetId(ds.getDatasetId()).stream()
                .filter(e -> !seen.contains(e.getExternalId()))
                .forEach(entries::delete);
            snapshots.save(SanctionsSnapshot.builder()
                .datasetId(ds.getDatasetId()).version(version)
                .kind(SanctionsSnapshot.KIND_FULL).entityCount(all.size()).status("COMPLETED").build());
            log.info("[Sanctions] {} scraped {} targets from NSC (v{})", DATASET_CODE, all.size(), version);
            return all.size();
        } catch (Throwable t) {
            rollback();
            log.warn("[Sanctions] NSC scrape failed: {}", t.getMessage());
            return (int) entries.countByDatasetId(ds.getDatasetId());
        }
    }

    private void saveEntry(Long datasetId, String version, NormalizedEntry n) {
        if (n == null || n.getExternalId() == null) return;
        SanctionsListEntry e = entries.findByDatasetIdAndExternalId(datasetId, n.getExternalId())
            .orElseGet(() -> SanctionsListEntry.builder()
                .datasetId(datasetId).externalId(n.getExternalId()).build());
        e.setSchemaType(n.getSchemaType());
        e.setCaption(n.getCaption());
        e.setName(n.getName());
        e.setFirstName(n.getFirstName());
        e.setMiddleName(n.getMiddleName());
        e.setLastName(n.getLastName());
        e.setRegistrationNumber(n.getRegistrationNumber());
        e.setIncorporationDate(n.getIncorporationDate());
        e.setAliases(n.getAliases());
        e.setCountries(n.getCountries());
        e.setNationality(n.getNationality());
        e.setBirthDates(n.getBirthDates());
        e.setBirthPlaces(n.getBirthPlaces());
        e.setAddresses(n.getAddresses());
        e.setPhoneNumbers(n.getPhoneNumbers());
        e.setIdentifiers(n.getIdentifiers());
        e.setTopics(n.getTopics());
        e.setPrograms(n.getPrograms());
        e.setReason(n.getReason());
        e.setComments(n.getComments());
        e.setPressRelease(n.getPressRelease());
        e.setNarrativeSummary(n.getNarrativeSummary());
        e.setBirthCountry(n.getBirthCountry());
        e.setBirthCity(n.getBirthCity());
        e.setSanctionDate(n.getSanctionDate());
        e.setReferenceNo(n.getReferenceNo());
        e.setListingDate(n.getListingDate());
        e.setAuthority(n.getAuthority());
        e.setSourceUrl(null);
        e.setDatasetVersion(version);
        e.setSearchText(buildSearchText(n));
        e.setUpdatedAt(Instant.now());
        entries.save(e);
    }

    private String buildSearchText(NormalizedEntry n) {
        Set<String> parts = new LinkedHashSet<>();
        if (n.getName() != null) parts.add(n.getName());
        if (n.getCaption() != null) parts.add(n.getCaption());
        if (n.getAliases() != null) parts.addAll(n.getAliases());
        if (n.getReferenceNo() != null) parts.add(n.getReferenceNo());
        return String.join(" ", parts).toLowerCase();
    }

    private void rollback() {
        try { em.clear(); } catch (Throwable ignored) {}
        try { TransactionAspectSupport.currentTransactionStatus().setRollbackOnly(); } catch (Throwable ignored) {}
    }
}
