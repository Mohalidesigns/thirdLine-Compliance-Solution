package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.SanctionsDatasetDto;
import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.SanctionsEntryDto;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsDataset;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsEntryDelta;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsListEntry;
import com.atheris.compliance.intelligence.backend.modules.screenlists.entity.SanctionsSnapshot;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsDatasetRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsEntryDeltaRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsListEntryRepository;
import com.atheris.compliance.intelligence.backend.modules.screenlists.repository.SanctionsSnapshotRepository;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SanctionsCatalogService {

    private final SanctionsDatasetRepository datasets;
    private final SanctionsSnapshotRepository snapshots;
    private final SanctionsListEntryRepository entries;
    private final SanctionsEntryDeltaRepository deltas;

    public Optional<SanctionsDataset> dataset(String code) {
        return datasets.findByCode(code);
    }

    public List<SanctionsDatasetDto> listDatasets() {
        List<SanctionsDatasetDto> out = new ArrayList<>();
        for (SanctionsDataset d : datasets.findByEnabledTrue()) {
            out.add(toDto(d));
        }
        return out;
    }

    public SanctionsDatasetDto toDto(SanctionsDataset d) {
        SanctionsSnapshot latest = snapshots.findTopByDatasetIdOrderByFetchedAtDesc(d.getDatasetId()).orElse(null);
        List<String> versions = new ArrayList<>(new LinkedHashSet<>(
            snapshots.findByDatasetIdOrderByFetchedAtDesc(d.getDatasetId()).stream()
                .map(SanctionsSnapshot::getVersion).toList()));
        return SanctionsDatasetDto.builder()
            .code(d.getCode()).label(d.getLabel()).country(d.getCountry()).authority(d.getAuthority())
            .sourceUrl(d.getSourceUrl())
            .latestVersion(latest == null ? null : latest.getVersion())
            .entityCount(entries.countByDatasetId(d.getDatasetId()))
            .lastUpdatedAt(latest == null ? null : latest.getFetchedAt())
            .availableVersions(versions)
            .build();
    }

    public org.springframework.data.domain.Page<SanctionsEntryDto> pageEntries(String code, int page, int size) {
        SanctionsDataset d = datasets.findByCode(code).orElseThrow();
        return entries.findByDatasetId(d.getDatasetId(), PageRequest.of(page, size)).map(this::toEntryDto);
    }

    public SanctionsEntryDto toEntryDto(SanctionsListEntry e) {
        return SanctionsEntryDto.builder()
            .externalId(e.getExternalId()).schemaType(e.getSchemaType()).caption(e.getCaption())
            .name(e.getName()).firstName(e.getFirstName()).middleName(e.getMiddleName()).lastName(e.getLastName())
            .position(e.getPosition()).title(e.getTitle())
            .registrationNumber(e.getRegistrationNumber()).incorporationDate(e.getIncorporationDate())
            .aliases(e.getAliases()).countries(e.getCountries()).nationality(e.getNationality())
            .birthDates(e.getBirthDates()).birthPlaces(e.getBirthPlaces()).addresses(e.getAddresses())
            .phoneNumbers(e.getPhoneNumbers()).identifiers(e.getIdentifiers()).topics(e.getTopics()).programs(e.getPrograms())
            .reason(e.getReason()).referenceNo(e.getReferenceNo()).listingDate(e.getListingDate())
            .comments(e.getComments()).pressRelease(e.getPressRelease()).narrativeSummary(e.getNarrativeSummary())
            .birthCountry(e.getBirthCountry()).birthCity(e.getBirthCity()).sanctionDate(e.getSanctionDate())
            .authority(e.getAuthority())
            .sourceUrl(e.getSourceUrl()).datasetVersion(e.getDatasetVersion())
            .build();
    }

    @Data
    @Builder
    public static class SyncPayload {
        private String datasetCode;
        private String latestVersion;
        private boolean fullRequired;
        private List<DeltaOp> deltas;
        private List<SanctionsEntryDto> entries;
    }

    @Data
    @Builder
    public static class DeltaOp {
        private String version;
        private String op;
        private String externalId;
        private SanctionsEntryDto entry;
    }

    public SyncPayload sync(String code, String sinceVersion) {
        SanctionsDataset d = datasets.findByCode(code).orElseThrow();
        SanctionsSnapshot latest = snapshots.findTopByDatasetIdOrderByFetchedAtDesc(d.getDatasetId()).orElse(null);
        if (latest == null) {
            return SyncPayload.builder().datasetCode(code).fullRequired(false).deltas(List.of()).entries(List.of()).build();
        }
        if (sinceVersion != null && !sinceVersion.isBlank() && sinceVersion.equals(latest.getVersion())) {
            return SyncPayload.builder().datasetCode(code).latestVersion(latest.getVersion())
                .fullRequired(false).deltas(List.of()).entries(List.of()).build();
        }
        List<SanctionsSnapshot> all = snapshots.findByDatasetIdOrderByFetchedAtDesc(d.getDatasetId());
        boolean sinceKnown = sinceVersion != null && !sinceVersion.isBlank()
            && all.stream().anyMatch(s -> s.getVersion().equals(sinceVersion));
        if (!sinceKnown) {
            List<SanctionsEntryDto> allEntries = entries.findByDatasetId(d.getDatasetId(),
                PageRequest.of(0, 100000)).map(this::toEntryDto).getContent();
            return SyncPayload.builder().datasetCode(code).latestVersion(latest.getVersion())
                .fullRequired(true).deltas(List.of()).entries(allEntries).build();
        }
        List<DeltaOp> ops = new ArrayList<>();
        boolean collecting = true;
        for (SanctionsSnapshot s : all) {
            if (s.getVersion().equals(sinceVersion)) { collecting = false; }
            if (!collecting && !s.getVersion().equals(sinceVersion)) {
                for (SanctionsEntryDelta dd : deltas.findByDatasetIdAndVersion(d.getDatasetId(), s.getVersion())) {
                    SanctionsEntryDto entry = null;
                    if (!"DEL".equals(dd.getOp())) {
                        entry = entries.findByDatasetIdAndExternalId(d.getDatasetId(), dd.getExternalId())
                            .map(this::toEntryDto).orElse(null);
                    }
                    ops.add(DeltaOp.builder().version(s.getVersion()).op(dd.getOp())
                        .externalId(dd.getExternalId()).entry(entry).build());
                }
            }
        }
        if (ops.isEmpty()) {
            List<SanctionsEntryDto> allEntries = entries.findByDatasetId(d.getDatasetId(),
                PageRequest.of(0, 100000)).map(this::toEntryDto).getContent();
            return SyncPayload.builder().datasetCode(code).latestVersion(latest.getVersion())
                .fullRequired(true).deltas(List.of()).entries(allEntries).build();
        }
        return SyncPayload.builder().datasetCode(code).latestVersion(latest.getVersion())
            .fullRequired(false).deltas(ops).entries(List.of()).build();
    }
}
