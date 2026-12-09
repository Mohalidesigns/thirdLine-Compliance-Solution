package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentStatsDto;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assessments")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentStatsService stats;

    @GetMapping("/stats")
    public ResponseEntity<AssessmentStatsDto> stats() {
        return ResponseEntity.ok(stats.stats());
    }
}
