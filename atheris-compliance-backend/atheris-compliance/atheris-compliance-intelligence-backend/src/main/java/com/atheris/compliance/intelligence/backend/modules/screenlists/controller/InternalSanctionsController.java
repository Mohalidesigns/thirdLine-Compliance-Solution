package com.atheris.compliance.intelligence.backend.modules.screenlists.controller;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.SanctionsDatasetDto;
import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.SanctionsEntryDto;
import com.atheris.compliance.intelligence.backend.modules.screenlists.service.SanctionsCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Tenant backends pull versioned sanctions lists here (X-Api-Key via ApiKeyFilter). */
@RestController
@RequestMapping("/api/v1/internal/sanctions")
@RequiredArgsConstructor
public class InternalSanctionsController {

    private final SanctionsCatalogService catalog;

    @Value("${atheris.sanctions.distribution-enabled:true}")
    private boolean distributionEnabled;

    @GetMapping("/datasets")
    public ResponseEntity<List<SanctionsDatasetDto>> datasets() {
        return ResponseEntity.ok(distributionEnabled ? catalog.listDatasets() : List.of());
    }

    @GetMapping("/{code}/entries")
    public ResponseEntity<Page<SanctionsEntryDto>> entries(
            @PathVariable String code,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "500") int size) {
        if (!distributionEnabled) return ResponseEntity.ok(Page.empty());
        return ResponseEntity.ok(catalog.pageEntries(code, page, size));
    }

    @GetMapping("/{code}/sync")
    public ResponseEntity<SanctionsCatalogService.SyncPayload> sync(
            @PathVariable String code,
            @RequestParam(required = false) String since) {
        if (!distributionEnabled) {
            return ResponseEntity.ok(SanctionsCatalogService.SyncPayload.builder()
                .datasetCode(code).fullRequired(false).deltas(List.of()).entries(List.of()).build());
        }
        return ResponseEntity.ok(catalog.sync(code, since));
    }
}
