package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.NormalizedEntry;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsDataset;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsEntryDelta;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsListEntry;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsProvider;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsSnapshot;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsDatasetRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsEntryDeltaRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsListEntryRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsProviderRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsSnapshotRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class SanctionsIngestionService {

    public static final String OPENSANCTIONS = "opensanctions";

    private final SanctionsProviderRepository providers;
    private final SanctionsDatasetRepository datasets;
    private final SanctionsSnapshotRepository snapshots;
    private final SanctionsListEntryRepository entries;
    private final SanctionsEntryDeltaRepository deltas;
    private final OpenSanctionsClient client;
    private final FollowTheMoneyParser parser;
    private final NscSanctionsImportService ngImport;
    private final ObjectMapper mapper;

    @PersistenceContext
    private EntityManager em;

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private SanctionsIngestionService self;

    @Value("${atheris.sanctions.ingest-enabled:true}")
    private boolean ingestEnabled;

    @Value("${atheris.sanctions.datasets:ng_nigsac_sanctions,un_sc_sanctions}")
    private String datasetCodes;

    @Value("${atheris.sanctions.ng-file-backed:true}")
    private boolean ngFileBacked;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        SanctionsProvider provider = providers.findByCode(OPENSANCTIONS).orElseGet(() ->
            providers.save(SanctionsProvider.builder()
                .code(OPENSANCTIONS).name("OpenSanctions").baseUrl(client.hasToken()
                    ? "https://delivery.opensanctions.com" : "https://data.opensanctions.org")
                .enabled(true).build()));
        for (String code : datasetCodes.split(",")) {
            String c = code.trim();
            if (c.isEmpty() || datasets.findByCode(c).isPresent()) continue;
            datasets.save(SanctionsDataset.builder()
                .providerId(provider.getProviderId()).code(c).label(labelFor(c))
                .country(countryFor(c)).authority(authorityFor(c))
                .sourceUrl("https://www.opensanctions.org/datasets/" + c + "/")
                .enabled(true).refreshMinutes(360).build());
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void scrapeNgOnStartup() {
        if (!ngFileBacked) return;
        try {
            ngImport.scrapeNgList();
        } catch (Throwable t) {
            log.warn("[Sanctions] NG scrape failed: {}", t.getMessage());
        }
    }

    private String labelFor(String code) {
        return switch (code) {
            case "ng_nigsac_sanctions" -> "Nigeria Sanctions List";
            case "un_sc_sanctions" -> "UN Security Council Consolidated Sanctions";
            default -> code;
        };
    }

    private String countryFor(String code) {
        return switch (code) {
            case "ng_nigsac_sanctions" -> "NG";
            case "un_sc_sanctions" -> "UN";
            default -> null;
        };
    }

    private String authorityFor(String code) {
        return switch (code) {
            case "ng_nigsac_sanctions" -> "Nigeria Sanctions Committee";
            case "un_sc_sanctions" -> "United Nations Security Council";
            default -> "OpenSanctions";
        };
    }

    @Scheduled(fixedDelayString = "${atheris.sanctions.ingest-interval-ms:21600000}", initialDelay = 60000)
    public void pollAll() {
        if (!ingestEnabled) return;
        if (ngFileBacked) {
            try {
                ngImport.scrapeNgList();
            } catch (Throwable t) {
                log.warn("[Sanctions] NG scrape failed: {}", t.getMessage());
            }
        }
        for (SanctionsDataset ds : datasets.findByEnabledTrue()) {
            if (ngFileBacked && NscSanctionsImportService.DATASET_CODE.equals(ds.getCode())) continue;
            try {
                self.ingestDataset(ds.getDatasetId());
            } catch (Throwable t) {
                log.warn("[Sanctions] ingest failed for {}: {}", ds.getCode(), t.getMessage());
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void ingestDataset(Long datasetId) {
        ingestDataset(datasetId, false);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void ingestDataset(Long datasetId, boolean force) {
        try {
            SanctionsDataset ds = datasets.findById(datasetId).orElse(null);
            if (ds == null) return;
            JsonNode index = mapper.readTree(client.indexJson(ds.getCode()));
            String latestVersion = index.path("version").asText(null);
            String deltaUrl = index.path("delta_url").asText(null);
            if (latestVersion == null) return;
            if (!force && snapshots.existsByDatasetIdAndVersion(datasetId, latestVersion)) return;
            if (force) {
                snapshots.deleteByDatasetId(datasetId);
                deltas.deleteByDatasetId(datasetId);
            }

            SanctionsSnapshot last = force ? null
                : snapshots.findTopByDatasetIdOrderByFetchedAtDesc(datasetId).orElse(null);
            boolean applied = false;
            if (last != null && deltaUrl != null && !deltaUrl.isBlank()) {
                List<String> known = client.deltaIndex(deltaUrl);
                List<String> pending = new ArrayList<>();
                for (String v : known) {
                    if (v.equals(latestVersion)) break;
                    if (v.compareTo(last.getVersion()) > 0) pending.add(v);
                }
                if (!pending.isEmpty() && pending.size() < known.size()) {
                    pending.sort(String::compareTo);
                    for (String v : pending) {
                        applyDelta(datasetId, ds.getCode(), v);
                    }
                    applied = true;
                }
            }
            int count;
            String kind;
            if (!applied) {
                count = fullReload(datasetId, ds.getCode(), latestVersion);
                kind = SanctionsSnapshot.KIND_FULL;
            } else {
                count = (int) entries.countByDatasetId(datasetId);
                kind = SanctionsSnapshot.KIND_DELTA;
            }
            snapshots.save(SanctionsSnapshot.builder().datasetId(datasetId).version(latestVersion)
                .kind(kind).entityCount(count).status("COMPLETED").build());
            log.info("[Sanctions] {} ingested {} targets to version {}", ds.getCode(), count, latestVersion);
        } catch (Throwable t) {
            modelRollback();
            log.warn("[Sanctions] ingest error dataset {}: {}", datasetId, t.getMessage(), t);
        }
    }

    private int fullReload(Long datasetId, String datasetCode, String version) {
        entries.deleteByDatasetId(datasetId);
        List<String> lines = new ArrayList<>() ;
        String body = client.entitiesFile(datasetCode, version);
        for (String line : body.split("\n")) {
            if (!line.isBlank()) lines.add(line.trim());
        }
        Folded folded = fold(lines);
        for (NormalizedEntry e : folded.targets.values()) {
            enrich(e, folded);
            saveEntry(datasetId, version, e);
        }
        return folded.targets.size();
    }

    private void applyDelta(Long datasetId, String datasetCode, String version) {
        String body = client.deltaFile(datasetCode, version);
        List<String> addModLines = new ArrayList<>();
        for (String line : body.split("\n")) {
            if (line.isBlank()) continue;
            JsonNode root;
            try {
                root = mapper.readTree(line.trim());
            } catch (Exception e) {
                continue;
            }
            String op = root.path("op").asText(null);
            JsonNode entity = root.path("entity");
            String id = entity.path("id").asText(null);
            if (op == null || id == null) continue;
            deltas.save(SanctionsEntryDelta.builder().datasetId(datasetId).version(version).op(op).externalId(id).build());
            if ("DEL".equals(op)) {
                if (parser.isTarget(entity.path("schema").asText(null))) {
                    entries.findByDatasetIdAndExternalId(datasetId, id).ifPresent(entries::delete);
                }
            } else {
                addModLines.add(line.trim());
            }
        }
        if (!addModLines.isEmpty()) {
            Folded folded = fold(addModLines);
            for (NormalizedEntry e : folded.targets.values()) {
                enrich(e, folded);
                saveEntry(datasetId, version, e);
            }
        }
    }

    private record Folded(Map<String, NormalizedEntry> targets, Map<String, List<String>> extraIdentifiers,
                          Map<String, String> authority, Map<String, Instant> listingDate) {}

    private Folded fold(List<String> lines) {
        Map<String, NormalizedEntry> targets = new HashMap<>();
        Map<String, List<String>> extraIds = new HashMap<>();
        Map<String, String> authority = new HashMap<>();
        Map<String, Instant> listingDate = new HashMap<>();

        List<JsonNode> subEntities = new ArrayList<>();
        for (String line : lines) {
            JsonNode entity = parser.read(line);
            if (entity == null) continue;
            String schema = parser.schemaOf(entity);
            if (parser.isTarget(schema)) {
                NormalizedEntry e = parser.normalize(entity);
                if (e != null) targets.put(e.getExternalId(), e);
            } else {
                subEntities.add(entity);
            }
        }
        for (JsonNode sub : subEntities) {
            String schema = parser.schemaOf(sub);
            String parent = parser.parentTargetId(sub);
            if (parent == null) continue;
            if ("Identification".equals(schema) || "Passport".equals(schema)) {
                JsonNode num = sub.path("properties").path("number");
                List<String> nums = new ArrayList<>();
                if (num.isArray()) for (JsonNode n : num) { String s = n.asText(null); if (s != null && !s.isBlank()) nums.add(s); }
                if (!nums.isEmpty()) extraIds.computeIfAbsent(parent, k -> new ArrayList<>()).addAll(nums);
            } else if ("Sanction".equals(schema)) {
                String auth = parser.authorityOf(sub);
                if (auth != null) authority.putIfAbsent(parent, auth);
                Instant ld = parser.listingDateOf(sub);
                if (ld != null) listingDate.putIfAbsent(parent, ld);
            }
        }
        return new Folded(targets, extraIds, authority, listingDate);
    }

    private void enrich(NormalizedEntry e, Folded folded) {
        List<String> extra = folded.extraIdentifiers().get(e.getExternalId());
        if (extra != null && e.getIdentifiers() != null) {
            Set<String> merged = new LinkedHashSet<>(e.getIdentifiers());
            merged.addAll(extra);
            e.setIdentifiers(new ArrayList<>(merged));
        }
        String auth = folded.authority().get(e.getExternalId());
        if (auth != null) e.setAuthority(auth);
        Instant ld = folded.listingDate().get(e.getExternalId());
        if (ld != null) e.setListingDate(ld);
    }

    private void saveEntry(Long datasetId, String version, NormalizedEntry n) {
        if (n == null) return;
        SanctionsListEntry e = entries.findByDatasetIdAndExternalId(datasetId, n.getExternalId())
            .orElseGet(() -> SanctionsListEntry.builder()
                .datasetId(datasetId).externalId(n.getExternalId()).build());
        e.setSchemaType(n.getSchemaType());
        e.setCaption(n.getCaption());
        e.setName(n.getName());
        e.setFirstName(n.getFirstName());
        e.setMiddleName(n.getMiddleName());
        e.setLastName(n.getLastName());
        e.setPosition(n.getPosition());
        e.setTitle(n.getTitle());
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
        e.setSourceUrl("https://www.opensanctions.org/entities/" + n.getExternalId() + "/");
        e.setLastChange(n.getLastChange());
        e.setRaw(n.getRaw());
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
        return String.join(" ", parts).toLowerCase();
    }

    private void modelRollback() {
        try { em.clear(); } catch (Throwable ignored) {}
        try { TransactionAspectSupport.currentTransactionStatus().setRollbackOnly(); } catch (Throwable ignored) {}
    }
}
