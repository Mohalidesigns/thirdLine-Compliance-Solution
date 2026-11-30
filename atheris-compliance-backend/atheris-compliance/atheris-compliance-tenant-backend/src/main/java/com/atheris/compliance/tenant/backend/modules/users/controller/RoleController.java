package com.atheris.compliance.tenant.backend.modules.users.controller;

import com.atheris.compliance.tenant.backend.modules.users.dto.RoleDto;
import com.atheris.compliance.tenant.backend.modules.users.dto.RoleRequest;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.service.RoleService;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rbac/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService service;

    @GetMapping
    public ResponseEntity<List<RoleDto>> list() {
        return ResponseEntity.ok(service.list());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole(" + AppRole.USER_MANAGERS + ")")
    public ResponseEntity<RoleDto> create(@RequestBody RoleRequest req, @AuthenticationPrincipal User u) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req, u.getUserId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole(" + AppRole.USER_MANAGERS + ")")
    public ResponseEntity<RoleDto> update(@PathVariable Integer id, @RequestBody RoleRequest req,
                                          @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.update(id, req, u.getUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole(" + AppRole.USER_MANAGERS + ")")
    public ResponseEntity<Void> deactivate(@PathVariable Integer id, @AuthenticationPrincipal User u) {
        service.deactivate(id, u.getUserId());
        return ResponseEntity.noContent().build();
    }
}
