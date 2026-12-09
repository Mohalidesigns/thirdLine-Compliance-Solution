package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentCampaignDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentCampaignRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.CampaignDecisionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentCampaignService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/assessment-campaigns")
@RequiredArgsConstructor
public class AssessmentCampaignController {

    private final AssessmentCampaignService service;

    @GetMapping
    public ResponseEntity<Page<AssessmentCampaignDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(service.search(q, status, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AssessmentCampaignDto> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentCampaignDto> create(@RequestBody AssessmentCampaignRequest req,
                                                        @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.create(req, u));
    }

    @PutMapping("/{id}")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentCampaignDto> update(@PathVariable Long id,
                                                        @RequestBody AssessmentCampaignRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @PutMapping("/{id}/submit")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentCampaignDto> submit(@PathVariable Long id, @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.submitForApproval(id, u));
    }

    @PutMapping("/{id}/decide")
    @PreAuthorize("hasAnyRole('" + AppRole.CCO + "','" + AppRole.TENANT_ADMIN + "')")
    public ResponseEntity<AssessmentCampaignDto> decide(@PathVariable Long id,
                                                        @RequestBody CampaignDecisionRequest req,
                                                        @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.decide(id, req.getDecision(), req.getNotes(), u));
    }

    @PutMapping("/{id}/launch")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentCampaignDto> launch(@PathVariable Long id, @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.launch(id, u));
    }
}
