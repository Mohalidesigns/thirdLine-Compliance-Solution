package com.atheris.compliance.tenant.backend.modules.users.controller;

import com.atheris.compliance.tenant.backend.modules.users.dto.UpdateUserPermissionsRequest;
import com.atheris.compliance.tenant.backend.modules.users.dto.UserPermissionsDto;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.service.UserPermissionService;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserPermissionController {

    private final UserPermissionService service;

    @GetMapping("/{id}/permissions")
    @PreAuthorize("hasAnyRole(" + AppRole.USER_MANAGERS + ")")
    public ResponseEntity<UserPermissionsDto> get(@PathVariable Integer id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PutMapping("/{id}/permissions")
    @PreAuthorize("hasAnyRole(" + AppRole.USER_MANAGERS + ")")
    public ResponseEntity<UserPermissionsDto> update(
            @PathVariable Integer id,
            @RequestBody UpdateUserPermissionsRequest req,
            @AuthenticationPrincipal User u) {
        return ResponseEntity.ok(service.update(id, req, u.getUserId()));
    }
}
