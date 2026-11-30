package com.atheris.compliance.tenant.backend.modules.users.service;

import com.atheris.compliance.tenant.backend.modules.audit.service.AuditService;
import com.atheris.compliance.tenant.backend.modules.users.dto.RoleDto;
import com.atheris.compliance.tenant.backend.modules.users.dto.RoleRequest;
import com.atheris.compliance.tenant.backend.modules.users.dto.ScreenAccessDto;
import com.atheris.compliance.tenant.backend.modules.users.entity.Role;
import com.atheris.compliance.tenant.backend.modules.users.entity.RolePermission;
import com.atheris.compliance.tenant.backend.modules.users.repository.RolePermissionRepository;
import com.atheris.compliance.tenant.backend.modules.users.repository.RoleRepository;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.rbac.Scope;
import com.atheris.compliance.tenant.backend.shared.rbac.Screen;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenAccess;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RoleService {

    private final RoleRepository roles;
    private final RolePermissionRepository rolePerms;
    private final UserRepository users;
    private final ScreenAccessService screenAccess;
    private final AuditService audit;

    public List<RoleDto> list() {
        List<Role> all = roles.findByIsActiveTrueOrderByNameAsc();
        Map<Integer, List<RolePermission>> byRole = rolePerms
            .findByRoleIdIn(all.stream().map(Role::getRoleId).toList())
            .stream().collect(Collectors.groupingBy(RolePermission::getRoleId));
        return all.stream().map(r -> toDto(r, byRole.getOrDefault(r.getRoleId(), List.of()))).toList();
    }

    public RoleDto get(Integer id) {
        Role r = roles.findById(id).orElseThrow(() -> ApiException.notFound("Role not found: " + id));
        return toDto(r, rolePerms.findByRoleId(id));
    }

    @Transactional
    public RoleDto create(RoleRequest req, Integer actorId) {
        if (req.getName() == null || req.getName().isBlank())
            throw ApiException.badRequest("invalid_name", "Role name is required");
        String code = uniqueCode(slug(req.getName()));
        Role role = roles.save(Role.builder()
            .code(code).name(req.getName().trim()).description(req.getDescription())
            .defaultScope(Scope.from(req.getScope()).name())
            .isSystem(false).isActive(true).build());
        savePermissions(role, req.getPermissions());
        screenAccess.evictRole(code);
        audit.log(actorId, "role_created", "role", role.getRoleId().longValue(), Map.of("code", code));
        return get(role.getRoleId());
    }

    @Transactional
    public RoleDto update(Integer id, RoleRequest req, Integer actorId) {
        Role role = roles.findById(id).orElseThrow(() -> ApiException.notFound("Role not found: " + id));
        if (Boolean.TRUE.equals(role.getIsSystem()))
            throw ApiException.conflict("system_role", "System roles cannot be edited");
        if (req.getName() != null && !req.getName().isBlank()) role.setName(req.getName().trim());
        if (req.getDescription() != null) role.setDescription(req.getDescription());
        if (req.getScope() != null && !req.getScope().isBlank()) role.setDefaultScope(Scope.from(req.getScope()).name());
        roles.save(role);
        if (req.getPermissions() != null) {
            rolePerms.deleteByRoleId(id);
            rolePerms.flush();
            savePermissions(role, req.getPermissions());
        }
        screenAccess.evictRole(role.getCode());
        audit.log(actorId, "role_updated", "role", id.longValue(), Map.of());
        return get(id);
    }

    @Transactional
    public void deactivate(Integer id, Integer actorId) {
        Role role = roles.findById(id).orElseThrow(() -> ApiException.notFound("Role not found: " + id));
        if (Boolean.TRUE.equals(role.getIsSystem()))
            throw ApiException.conflict("system_role", "System roles cannot be removed");
        long inUse = users.findByRoleAndIsActiveTrue(role.getCode()).size();
        if (inUse > 0)
            throw ApiException.conflict("role_in_use", "Reassign the " + inUse + " active user(s) on this role first");
        role.setIsActive(false);
        roles.save(role);
        screenAccess.evictRole(role.getCode());
        audit.log(actorId, "role_deactivated", "role", id.longValue(), Map.of());
    }

    private void savePermissions(Role role, List<ScreenAccessDto> perms) {
        if (perms == null) return;
        List<RolePermission> rows = new ArrayList<>();
        for (ScreenAccessDto p : perms) {
            Screen s = ScreenCatalog.byKey(p.getResource());
            if (s == null) continue;
            rows.add(RolePermission.builder()
                .roleId(role.getRoleId()).resource(s.name())
                .accessLevel(ScreenAccess.from(p.getAccess()).name()).build());
        }
        rolePerms.saveAll(rows);
    }

    private RoleDto toDto(Role role, List<RolePermission> perms) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Screen s : Screen.values()) m.put(s.name(), ScreenAccess.NONE.name());
        for (RolePermission p : perms) m.put(p.getResource(), p.getAccessLevel());
        return RoleDto.builder()
            .roleId(role.getRoleId()).code(role.getCode()).name(role.getName())
            .description(role.getDescription()).scope(role.getDefaultScope())
            .isSystem(role.getIsSystem()).permissions(m).build();
    }

    private static String slug(String name) {
        return name.trim().toUpperCase().replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    private String uniqueCode(String base) {
        String stem = base == null || base.isBlank() ? "CUSTOM" : base;
        String candidate = stem;
        int i = 2;
        while (roles.existsByCode(candidate)) candidate = stem + "_" + i++;
        return candidate;
    }
}
