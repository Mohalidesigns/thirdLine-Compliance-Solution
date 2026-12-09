package com.atheris.compliance.tenant.backend.modules.users.service;

import com.atheris.compliance.tenant.backend.modules.users.entity.Role;
import com.atheris.compliance.tenant.backend.modules.users.entity.RolePermission;
import com.atheris.compliance.tenant.backend.modules.users.repository.RolePermissionRepository;
import com.atheris.compliance.tenant.backend.modules.users.repository.RoleRepository;
import com.atheris.compliance.tenant.backend.shared.rbac.Screen;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenAccess;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class RoleSeeder {

    private final RoleRepository roles;
    private final RolePermissionRepository rolePerms;
    private final ScreenAccessService screenAccessService;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        seedRole(AppRole.TENANT_ADMIN, "Tenant Admin", "Full control of the workspace", "ORGANISATION", all(ScreenAccess.WRITE));
        seedRole(AppRole.CCO, "Chief Compliance Officer", "Approves returns, control tests, findings and assessments", "ORGANISATION", all(ScreenAccess.WRITE));
        seedRole(AppRole.ANALYST, "Compliance Analyst", "Runs compliance work across the organisation", "ORGANISATION", all(ScreenAccess.WRITE));
        seedRole(AppRole.VIEWER, "Organisation Viewer", "Read-only across the organisation", "ORGANISATION", all(ScreenAccess.READ));
        seedRole(AppRole.DEPARTMENT_VIEW, "Department Editor", "Can edit and manage within their department", "DEPARTMENT", all(ScreenAccess.WRITE));
        seedRole(AppRole.UNIT_VIEW, "Unit Editor", "Can edit and manage within their unit", "UNIT", all(ScreenAccess.WRITE));
        seedRole(AppRole.DEPARTMENT_AUDIT, "Department Viewer", "Read-only within their department", "DEPARTMENT", all(ScreenAccess.READ));
        seedRole(AppRole.UNIT_AUDIT, "Unit Viewer", "Read-only within their unit", "UNIT", all(ScreenAccess.READ));
        seedRole(AppRole.RETURN_CONTRIBUTOR, "Return Contributor", "Submits returns within their team", "DEPARTMENT",
            some(Screen.DASHBOARD, Screen.TASKS, Screen.RETURNS, Screen.FINDINGS, Screen.EVIDENCE));
        seedRole(AppRole.CONTROL_CONTRIBUTOR, "Control Contributor", "Records control tests and remediation within their team", "DEPARTMENT",
            some(Screen.DASHBOARD, Screen.TASKS, Screen.CONTROLS, Screen.FINDINGS, Screen.EVIDENCE));
        seedRole(AppRole.USER_ADMIN, "User Admin", "Manages users and their per-screen access", "ORGANISATION",
            some(Screen.DASHBOARD, Screen.SETTINGS, Screen.USERS, Screen.ORGANIZATION, Screen.AUDIT_TRAIL));
        seedPerScreenRoles();
        screenAccessService.evictAll();
        log.info("[Rbac] seeded {} system roles", AppRole.SYSTEM.size());
    }

    private void seedPerScreenRoles() {
        for (Screen s : Screen.values()) {
            seedRole(s.name() + "_VIEWER", s.label() + " Viewer",
                "Read-only access to " + s.label(), "ORGANISATION", only(s, ScreenAccess.READ));
            seedRole(s.name() + "_EDITOR", s.label() + " Editor",
                "Create and edit within " + s.label(), "ORGANISATION", only(s, ScreenAccess.WRITE));
        }
    }

    private void seedRole(String code, String name, String description, String scope, Map<Screen, ScreenAccess> matrix) {
        Role role = roles.findByCode(code).orElse(null);
        if (role == null) {
            role = roles.save(Role.builder()
                .code(code).name(name).description(description).defaultScope(scope)
                .isSystem(true).isActive(true).build());
        } else {
            role.setName(name);
            role.setDescription(description);
            role.setDefaultScope(scope);
            role.setIsSystem(true);
            roles.save(role);
        }
        rolePerms.deleteByRoleId(role.getRoleId());
        rolePerms.flush();
        Integer roleId = role.getRoleId();
        List<RolePermission> rows = new ArrayList<>();
        matrix.forEach((screen, access) -> rows.add(RolePermission.builder()
            .roleId(roleId).resource(screen.name()).accessLevel(access.name()).build()));
        rolePerms.saveAll(rows);
    }

    private static Map<Screen, ScreenAccess> all(ScreenAccess access) {
        Map<Screen, ScreenAccess> m = new EnumMap<>(Screen.class);
        for (Screen s : Screen.values()) m.put(s, access);
        return m;
    }

    private static Map<Screen, ScreenAccess> some(Screen... screens) {
        Map<Screen, ScreenAccess> m = new EnumMap<>(Screen.class);
        for (Screen s : Screen.values()) m.put(s, ScreenAccess.NONE);
        for (Screen s : screens) m.put(s, ScreenAccess.WRITE);
        return m;
    }

    private static Map<Screen, ScreenAccess> only(Screen screen, ScreenAccess access) {
        Map<Screen, ScreenAccess> m = new EnumMap<>(Screen.class);
        for (Screen s : Screen.values()) m.put(s, ScreenAccess.NONE);
        m.put(screen, access);
        return m;
    }
}
