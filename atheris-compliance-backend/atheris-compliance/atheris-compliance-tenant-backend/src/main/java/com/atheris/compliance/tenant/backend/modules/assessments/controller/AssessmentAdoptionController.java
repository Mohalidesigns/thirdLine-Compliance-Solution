package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AdoptionRequestDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AdoptionRequestRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.ApproveAdoptionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentAdoptionService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/assessment-adoptions")
@RequiredArgsConstructor
public class AssessmentAdoptionController {

    private final AssessmentAdoptionService service;

    @GetMapping
    public ResponseEntity<List<AdoptionRequestDto>> list(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(service.list(status));
    }

    @GetMapping("/queue")
    public ResponseEntity<List<AdoptionRequestDto>> queue() {
        return ResponseEntity.ok(service.queue());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdoptionRequestDto> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AdoptionRequestDto> submit(@RequestBody AdoptionRequestRequest req,
                                                     @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.submit(req, u));
    }

    @PutMapping("/{id}/decide")
    @PreAuthorize("hasAnyRole('" + AppRole.CCO + "','" + AppRole.TENANT_ADMIN + "')")
    public ResponseEntity<AdoptionRequestDto> decide(@PathVariable Long id,
                                                     @RequestBody ApproveAdoptionRequest req,
                                                     @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.decide(id, req.getDecision(), req.getNotes(), u));
    }

    @PutMapping("/{id}/complete")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AdoptionRequestDto> complete(@PathVariable Long id, @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.complete(id, u));
    }
}
