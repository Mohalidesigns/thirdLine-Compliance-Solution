package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentInstanceDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.SaveResponsesRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.SubmitInstanceRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AttestationRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.InstanceDecisionRequest;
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
        return ResponseEntity.ok(service.search(q, status, campaignId, respondentUserId, u, mine, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AssessmentInstanceDto> get(@PathVariable Long id, @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.get(id, u));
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

    @PutMapping("/{id}/respondent-submit")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> submitResponses(@PathVariable Long id,
                                                                 @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.submit(id, u, false, null));
    }

    @GetMapping("/review-queue")
    @PreAuthorize("hasRole('TENANT_ADMIN') or hasAuthority('PERM_READ_ASSESSMENTS') or hasAuthority('PERM_WRITE_ASSESSMENTS')")
    public ResponseEntity<Page<AssessmentInstanceDto>> reviewQueue(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.reviewQueue(q, u, page, size));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Page<AssessmentInstanceDto>> history(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.completedHistory(q, campaignId, u, page, size));
    }

    @PostMapping("/{id}/attest")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> attest(@PathVariable Long id,
                                                        @RequestBody AttestationRequest req,
                                                        @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.attest(id, req, u));
    }

    @PutMapping("/{id}/review")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> review(@PathVariable Long id,
                                                        @RequestBody InstanceDecisionRequest req,
                                                        @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.decideReview(id, req, u));
    }

    @PutMapping("/{id}/attestation-review")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentInstanceDto> reviewAttestation(@PathVariable Long id,
                                                                   @RequestBody InstanceDecisionRequest req,
                                                                   @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.reviewAttestation(id, req, u));
    }

    @PutMapping("/{id}/final-decision")
    @PreAuthorize("hasAnyRole('CCO','TENANT_ADMIN')")
    public ResponseEntity<AssessmentInstanceDto> finalDecision(@PathVariable Long id,
                                                               @RequestBody InstanceDecisionRequest req,
                                                               @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.decideFinal(id, req, u));
    }

    @PostMapping("/responses/{responseId}/convert-gap")
    @PreAuthorize("hasAuthority('PERM_WRITE_ASSESSMENTS') and hasAuthority('PERM_WRITE_FINDINGS') or hasAuthority('PERM_ADMIN')")
    public ResponseEntity<?> convertGap(@PathVariable Long responseId, @AuthenticationPrincipal User u) {
        return ResponseEntity.status(201).body(service.convertGap(responseId, u));
    }
}
