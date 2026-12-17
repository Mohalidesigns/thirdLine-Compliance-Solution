package com.atheris.compliance.tenant.backend.modules.obligations.controller;

import com.atheris.compliance.tenant.backend.modules.obligations.dto.*;
import com.atheris.compliance.tenant.backend.modules.obligations.entity.RiskType;
import com.atheris.compliance.tenant.backend.modules.obligations.repository.RiskTypeRepository;
import com.atheris.compliance.tenant.backend.modules.obligations.service.ObligationService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/obligations")
@RequiredArgsConstructor
public class ObligationController {

    private final ObligationService service;
    private final RiskTypeRepository riskTypes;

    @GetMapping("/risk-types")
    public ResponseEntity<List<RiskType>> listRiskTypes() {
        return ResponseEntity.ok(riskTypes.findAllByOrderByDisplayOrderAsc());
    }

    @GetMapping("/register")
    public ResponseEntity<Page<ObligationRegisterItem>> register(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String risk,
            @RequestParam(required = false) String regulator,
            @RequestParam(required = false) String areaOfFocus,
            @RequestParam(required = false) String owner,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean noControl,
            @RequestParam(required = false) Long instrumentId,
            @RequestParam(required = false) String act,
            @RequestParam(required = false) Boolean hasReturns,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String cells,
            @RequestParam(required = false) String riskView,
            @RequestParam(required = false) Integer departmentId,
            @RequestParam(required = false) Boolean active,
            Pageable p) {
        return ResponseEntity.ok(service.getRegisterList(
            q, risk, regulator, areaOfFocus, owner, status, noControl, instrumentId, act, hasReturns,
            state, cells, riskView, departmentId, active, p));
    }

    @GetMapping("/stats")
    public ResponseEntity<ObligationStats> stats() {
        return ResponseEntity.ok(service.getStats());
    }

    @PostMapping
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<ObligationRegisterItem> create(
            @Valid @RequestBody ObligationRequest req,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.createObligation(req, u.getUserId()));
    }

    @PutMapping("/obligation/{obligationId}")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<ObligationRegisterItem> update(
            @PathVariable Long obligationId,
            @Valid @RequestBody ObligationRequest req,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.updateObligation(obligationId, req, u.getUserId()));
    }

    @GetMapping("/linked-controls")
    public ResponseEntity<List<LinkedControlOption>> linkedControls(@RequestParam List<Long> obligationIds) {
        return ResponseEntity.ok(service.linkedControls(obligationIds));
    }

    @PutMapping("/{id}/active")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> setActive(
            @PathVariable Long id,
            @RequestParam boolean active,
            @RequestParam(required = false) List<Integer> activateControlIds,
            @AuthenticationPrincipal User u) {
        service.setActive(id, active, activateControlIds, u.getUserId());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/bulk-activation")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<java.util.Map<String, Integer>> bulkActivation(
            @RequestBody com.atheris.compliance.tenant.backend.shared.dto.BulkActivationRequest req,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(java.util.Map.of("changed", service.bulkActivation(req, u.getUserId())));
    }

    @DeleteMapping("/obligation/{obligationId}")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> delete(
            @PathVariable Long obligationId,
            @AuthenticationPrincipal User u) {
        service.deleteObligation(obligationId, u.getUserId());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/obligation/{obligationId}")
    public ResponseEntity<ObligationDetailView> obligationDetail(@PathVariable Long obligationId) {
        return ResponseEntity.ok(service.getObligationDetail(obligationId));
    }

    @PutMapping("/obligation/{obligationId}/returns")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> linkReturns(
            @PathVariable Long obligationId,
            @RequestBody LinkReturnRequest req,
            @AuthenticationPrincipal User u) {
        service.linkReturns(obligationId, req.getLinkedReturnIds(), u.getUserId());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/inbox")
    public ResponseEntity<Page<InboxItemResponse>> inbox(Pageable p) {
        return ResponseEntity.ok(service.getInbox(p));
    }

    @GetMapping("/{id}/detail")
    public ResponseEntity<ObligationDetailResponse> detail(@PathVariable Long id) {
        return ResponseEntity.ok(service.getDetail(id));
    }

    @PostMapping("/{id}/classify")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<ObligationClassificationDto> classify(
            @PathVariable Long id,
            @Valid @RequestBody ClassifyObligationRequest req,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.classify(id, req, u.getUserId()));
    }

    @PutMapping("/{id}/classify")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<ObligationClassificationDto> update(
            @PathVariable Long id,
            @Valid @RequestBody ClassifyObligationRequest req,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.classify(id, req, u.getUserId()));
    }

    @PutMapping("/{id}/owner")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> assignOwner(
            @PathVariable Long id,
            @RequestBody AssignOwnerRequest req,
            @AuthenticationPrincipal User u) {
        service.assignOwner(id, req, u.getUserId());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}/risk")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> updateRisk(
            @PathVariable Long id,
            @RequestBody RiskAssessmentRequest req,
            @AuthenticationPrincipal User u) {
        service.updateRisk(id, req, u.getUserId());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}/controls")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> linkControls(
            @PathVariable Long id,
            @RequestBody LinkControlsRequest req,
            @AuthenticationPrincipal User u) {
        service.linkControls(id, req, u.getUserId());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}/sanctions")
    @PreAuthorize(AppRole.WRITE_OBLIGATIONS)
    public ResponseEntity<Void> linkSanctions(
            @PathVariable Long id,
            @RequestBody LinkSanctionsRequest req,
            @AuthenticationPrincipal User u) {
        service.linkSanctions(id, req.getLinkedSanctionIds(), u.getUserId());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<?>> history(@PathVariable Long id) {
        return ResponseEntity.ok(service.getHistory(id));
    }
}
