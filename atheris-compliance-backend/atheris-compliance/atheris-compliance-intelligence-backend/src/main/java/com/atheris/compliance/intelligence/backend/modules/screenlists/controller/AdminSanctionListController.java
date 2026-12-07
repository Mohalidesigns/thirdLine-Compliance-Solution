package com.atheris.compliance.intelligence.backend.modules.screenlists.controller;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.SanctionsDatasetDto;
import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.SanctionsEntryDto;
import com.atheris.compliance.intelligence.backend.modules.screenlists.service.NscSanctionsImportService;
import com.atheris.compliance.intelligence.backend.modules.screenlists.service.SanctionsCatalogService;
import com.atheris.compliance.intelligence.backend.modules.screenlists.service.SanctionsIngestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/sanctions-lists")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class AdminSanctionListController {

    private final SanctionsCatalogService catalog;
    private final SanctionsIngestionService ingestion;
    private final NscSanctionsImportService ngImport;

    @GetMapping("/datasets")
    public ResponseEntity<List<SanctionsDatasetDto>> datasets() {
        return ResponseEntity.ok(catalog.listDatasets());
    }

    @GetMapping("/{code}/entries")
    public ResponseEntity<Page<SanctionsEntryDto>> entries(
            @PathVariable String code,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(catalog.pageEntries(code, page, size));
    }

    @PostMapping("/{code}/ingest")
    public ResponseEntity<Void> ingest(@PathVariable String code,
                                       @RequestParam(defaultValue = "false") boolean force) {
        if (NscSanctionsImportService.DATASET_CODE.equals(code)) {
            ngImport.scrapeNgList();
        } else {
            catalog.dataset(code).ifPresent(d -> ingestion.ingestDataset(d.getDatasetId(), force));
        }
        return ResponseEntity.accepted().build();
    }
}
