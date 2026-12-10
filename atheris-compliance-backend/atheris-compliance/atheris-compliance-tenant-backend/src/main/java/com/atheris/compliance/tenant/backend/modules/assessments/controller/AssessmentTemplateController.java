package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentTemplateDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentTemplateRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.TemplateQuestionDto;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentTemplateService;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/assessment-templates")
@RequiredArgsConstructor
public class AssessmentTemplateController {

    private final AssessmentTemplateService service;

    @GetMapping
    public ResponseEntity<Page<AssessmentTemplateDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(service.search(q, category, status, page, size));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<String>> categories() {
        return ResponseEntity.ok(service.categories());
    }

    @GetMapping("/adopted")
    public ResponseEntity<Page<AssessmentTemplateDto>> adopted(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(service.searchAdopted(q, category, page, size));
    }

    @GetMapping("/available")
    public ResponseEntity<Page<AssessmentTemplateDto>> available(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(service.searchAvailable(q, category, status, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AssessmentTemplateDto> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @GetMapping("/{id}/questionnaire")
    public ResponseEntity<List<TemplateQuestionDto>> questionnaire(@PathVariable Long id) {
        return ResponseEntity.ok(service.questionnaire(id));
    }

    @PostMapping
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentTemplateDto> create(@RequestBody AssessmentTemplateRequest req,
                                                        @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.create(req, u == null ? null : u.getUserId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentTemplateDto> update(@PathVariable Long id, @RequestBody AssessmentTemplateRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @PostMapping("/{id}/copy")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentTemplateDto> copy(@PathVariable Long id, @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.copy(id, u == null ? null : u.getUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
