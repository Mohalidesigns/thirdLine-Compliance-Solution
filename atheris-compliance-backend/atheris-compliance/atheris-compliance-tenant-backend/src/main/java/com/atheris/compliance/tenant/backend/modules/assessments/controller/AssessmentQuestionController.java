package com.atheris.compliance.tenant.backend.modules.assessments.controller;

import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentQuestionDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.AssessmentQuestionRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.QuestionThemeDto;
import com.atheris.compliance.tenant.backend.modules.assessments.dto.QuestionThemeRequest;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentQuestionService;
import com.atheris.compliance.tenant.backend.modules.assessments.service.AssessmentQuestionThemeService;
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
@RequestMapping("/api/v1/assessment-questions")
@RequiredArgsConstructor
public class AssessmentQuestionController {

    private final AssessmentQuestionService service;
    private final AssessmentQuestionThemeService themes;

    @GetMapping
    public ResponseEntity<Page<AssessmentQuestionDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer themeId,
            @RequestParam(required = false) String responseType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(service.search(q, themeId, responseType, status, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AssessmentQuestionDto> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentQuestionDto> create(@RequestBody AssessmentQuestionRequest req,
                                                        @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.create(req, u == null ? null : u.getUserId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<AssessmentQuestionDto> update(@PathVariable Long id, @RequestBody AssessmentQuestionRequest req) {
        return ResponseEntity.ok(service.update(id, req));
    }

    @PutMapping("/{id}/archive")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<Void> archive(@PathVariable Long id) {
        service.archive(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/themes")
    public ResponseEntity<List<QuestionThemeDto>> themes(@RequestParam(required = false, defaultValue = "false") boolean activeOnly) {
        return ResponseEntity.ok(themes.list(activeOnly));
    }

    @PostMapping("/themes")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<QuestionThemeDto> createTheme(@RequestBody QuestionThemeRequest req) {
        return ResponseEntity.ok(themes.create(req));
    }

    @PutMapping("/themes/{id}")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<QuestionThemeDto> updateTheme(@PathVariable Integer id, @RequestBody QuestionThemeRequest req) {
        return ResponseEntity.ok(themes.update(id, req));
    }

    @PutMapping("/themes/{id}/disable")
    @PreAuthorize(AppRole.WRITE_ASSESSMENTS)
    public ResponseEntity<Void> disableTheme(@PathVariable Integer id) {
        themes.disable(id);
        return ResponseEntity.noContent().build();
    }
}
