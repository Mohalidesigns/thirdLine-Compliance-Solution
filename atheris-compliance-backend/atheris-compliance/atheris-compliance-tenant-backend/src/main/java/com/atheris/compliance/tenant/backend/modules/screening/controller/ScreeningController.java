package com.atheris.compliance.tenant.backend.modules.screening.controller;

import com.atheris.compliance.tenant.backend.modules.screening.dto.*;
import com.atheris.compliance.tenant.backend.modules.screening.service.ScreeningService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/screening")
@RequiredArgsConstructor
public class ScreeningController {

    private final ScreeningService service;

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<Page<ScreeningEntryItem>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String datasetCode,
            @RequestParam(required = false) String schemaType,
            Pageable p) {
        return ResponseEntity.ok(service.search(q, datasetCode, schemaType, p));
    }

    @GetMapping("/entries/{id}")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<ScreeningEntryItem> entry(@PathVariable Long id) {
        return ResponseEntity.ok(service.getEntry(id));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<ScreeningStatsDto> stats() {
        return ResponseEntity.ok(service.stats());
    }

    @GetMapping("/monitored")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<Page<MonitoredEntityDto>> monitored(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean matched,
            Pageable p) {
        return ResponseEntity.ok(service.listMonitored(q, status, matched, p));
    }

    @PostMapping("/monitored")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<MonitoredEntityDto> create(@Valid @RequestBody MonitoredEntityRequest req,
                                                     @AuthenticationPrincipal User u) {
        return ResponseEntity.status(201).body(service.createMonitored(req, u.getUserId()));
    }

    @PutMapping("/monitored/{id}")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<MonitoredEntityDto> update(@PathVariable Long id,
                                                     @RequestBody MonitoredEntityRequest req,
                                                     @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.updateMonitored(id, req, u.getUserId()));
    }

    @DeleteMapping("/monitored/{id}")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User u) {
        service.deleteMonitored(id, u.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/monitored/{id}/rescreen")
    @PreAuthorize("hasAnyRole('" + AppRole.TENANT_ADMIN + "','" + AppRole.CCO + "','" + AppRole.ANALYST + "')")
    public ResponseEntity<MonitoredEntityDto> rescreen(@PathVariable Long id) {
        return ResponseEntity.ok(service.reScreenEntity(id));
    }
}
