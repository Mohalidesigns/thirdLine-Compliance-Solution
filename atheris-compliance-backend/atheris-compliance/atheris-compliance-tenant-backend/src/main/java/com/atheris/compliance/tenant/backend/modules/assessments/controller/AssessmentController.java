package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentStatsDto;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentStatsService;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentInstanceService;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentReportDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/v1/assessments")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentStatsService stats;
    private final AssessmentInstanceService instances;

    @GetMapping("/stats")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasAuthority('PERM_READ_ASSESSMENTS') or hasAuthority('PERM_WRITE_ASSESSMENTS')")
    public ResponseEntity<AssessmentStatsDto> stats() {
        return ResponseEntity.ok(stats.stats());
    }

    @GetMapping("/reports")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasAuthority('PERM_READ_ASSESSMENTS') or hasAuthority('PERM_WRITE_ASSESSMENTS')")
    public ResponseEntity<AssessmentReportDto> report(@org.springframework.web.bind.annotation.RequestParam(required = false) Long campaignId) {
        return ResponseEntity.ok(instances.report(campaignId));
    }
}
