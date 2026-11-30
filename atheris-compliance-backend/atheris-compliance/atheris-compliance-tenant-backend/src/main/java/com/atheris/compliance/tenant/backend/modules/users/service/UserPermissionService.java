package com.atheris.compliance.tenant.backend.modules.users.service;

import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.users.dto.ScreenAccessDto;
import com.atheris.compliance.tenant.backend.modules.users.dto.UpdateUserPermissionsRequest;
import com.atheris.compliance.tenant.backend.modules.users.dto.UserPermissionsDto;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.entity.UserPermission;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserPermissionRepository;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.rbac.Scope;
import com.atheris.compliance.tenant.backend.shared.rbac.Screen;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenAccess;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenCatalog;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserPermissionService {

    private final UserRepository users;
    private final UserPermissionRepository permissions;
    private final ScreenAccessService screenAccess;
    private final AuditService audit;

    public UserPermissionsDto get(Integer userId) {
        User u = users.findById(userId)
            .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        List<UserPermission> rows = permissions.findByUserId(userId);
        return UserPermissionsDto.builder()
            .userId(userId)
            .role(u.getRole())
            .scope(u.getScope())
            .defaults(toKeys(screenAccess.defaultsForRole(u.getRole())))
            .effective(toKeys(screenAccess.effective(u, rows)))
            .catalog(catalog())
            .build();
    }

    @Transactional
    public UserPermissionsDto update(Integer userId, UpdateUserPermissionsRequest req, Integer actorId) {
        User u = users.findById(userId)
            .orElseThrow(() -> ApiException.notFound("User not found: " + userId));
        if (req.getScope() != null && !req.getScope().isBlank()) {
            u.setScope(Scope.from(req.getScope()).name());
            users.save(u);
        }
        if (req.getPermissions() != null) {
            Map<Screen, ScreenAccess> defaults = screenAccess.defaultsForRole(u.getRole());
            permissions.deleteByUserId(userId);
            permissions.flush();
            List<UserPermission> rows = new ArrayList<>();
            for (ScreenAccessDto p : req.getPermissions()) {
                Screen s = ScreenCatalog.byKey(p.getResource());
                if (s == null) throw ApiException.badRequest("invalid_resource", "Unknown screen: " + p.getResource());
                ScreenAccess a = ScreenAccess.from(p.getAccess());
                if (a == defaults.getOrDefault(s, ScreenAccess.NONE)) continue;
                rows.add(UserPermission.builder()
                    .userId(userId).resource(s.name()).accessLevel(a.name()).build());
            }
            permissions.saveAll(rows);
        }
        audit.log(actorId, "user_permissions_updated", "user", userId.longValue(),
            Map.of("scope", u.getScope()));
        return get(userId);
    }

    private static List<ScreenDto> catalog() {
        List<ScreenDto> list = new ArrayList<>();
        for (Screen s : Screen.values()) {
            list.add(new ScreenDto(s.name(), s.label(), s.group(), s.route()));
        }
        return list;
    }

    private static Map<String, String> toKeys(Map<Screen, ScreenAccess> map) {
        Map<String, String> out = new LinkedHashMap<>();
        map.forEach((s, a) -> out.put(s.name(), a.name()));
        return out;
    }
}
