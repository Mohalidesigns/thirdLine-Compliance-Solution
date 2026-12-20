package com.atheris.compliance.tenant.backend.modules.sources.controller;

import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceDto;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceListItem;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceRequest;
import com.atheris.compliance.tenant.backend.modules.sources.dto.ComplianceSourceStatsDto;
import com.atheris.compliance.tenant.backend.modules.sources.service.ComplianceSourceService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/compliance-sources")
@RequiredArgsConstructor
public class ComplianceSourceController {

    private final ComplianceSourceService service;

    @GetMapping
    public ResponseEntity<Page<ComplianceSourceListItem>> list(
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String q,
            Pageable p) {
        return ResponseEntity.ok(service.list(kind, q, p));
    }

    @GetMapping("/stats")
    public ResponseEntity<ComplianceSourceStatsDto> stats() {
        return ResponseEntity.ok(service.stats());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ComplianceSourceDto> detail(@PathVariable Long id) {
        return ResponseEntity.ok(service.detail(id));
    }

    @PostMapping
    public ResponseEntity<ComplianceSourceDto> create(@RequestBody ComplianceSourceRequest req,
                                                      @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.create(req, u == null ? null : u.getUserId()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ComplianceSourceDto> update(@PathVariable Long id, @RequestBody ComplianceSourceRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
