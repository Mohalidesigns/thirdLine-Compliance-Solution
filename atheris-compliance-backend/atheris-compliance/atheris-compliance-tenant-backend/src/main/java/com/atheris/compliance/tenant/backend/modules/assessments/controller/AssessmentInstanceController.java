package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentInstanceDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.SaveResponsesRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.SubmitInstanceRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentInstanceService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/assessment-instances")
@RequiredArgsConstructor
public class AssessmentInstanceController {

    private final AssessmentInstanceService service;

    @GetMapping
    public ResponseEntity<Page<AssessmentInstanceDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Integer respondentUserId,
            @RequestParam(required = false, defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User u) {
        Integer current = u == null ? null : u.getUserId();
        return ResponseEntity.ok(service.search(q, status, campaignId, respondentUserId, current, mine, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AssessmentInstanceDto> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}/start")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> start(@PathVariable Long id, @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.start(id, u));
    }

    @PutMapping("/{id}/responses")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> saveResponses(@PathVariable Long id,
                                                               @RequestBody SaveResponsesRequest req,
                                                               @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.saveResponses(id, req, u));
    }

    @PutMapping("/{id}/submit")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> submit(@PathVariable Long id,
                                                        @RequestBody(required = false) SubmitInstanceRequest req,
                                                        @AuthenticationPrincipal User u) {
        boolean attest = req != null && Boolean.TRUE.equals(req.getAttest());
        String statement = req == null ? null : req.getAttestationStatement();
        return ResponseEntity.ok(service.submit(id, u, attest, statement));
    }
}
