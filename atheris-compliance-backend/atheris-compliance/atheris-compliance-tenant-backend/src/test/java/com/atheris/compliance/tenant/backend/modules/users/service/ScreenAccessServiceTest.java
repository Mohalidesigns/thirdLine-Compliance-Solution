package com.atheris.compliance.tenant.backend.modules.users.service;

import com.atheris.compliance.tenant.backend.modules.users.entity.Role;
import com.atheris.compliance.tenant.backend.modules.users.entity.RolePermission;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.entity.UserPermission;
import com.atheris.compliance.tenant.backend.modules.users.repository.RolePermissionRepository;
import com.atheris.compliance.tenant.backend.modules.users.repository.RoleRepository;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserPermissionRepository;
import com.atheris.compliance.tenant.backend.shared.rbac.Scope;
import com.atheris.compliance.tenant.backend.shared.rbac.Screen;
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenAccess;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScreenAccessServiceTest {

    private final RoleRepository roles = mock(RoleRepository.class);
    private final RolePermissionRepository rolePerms = mock(RolePermissionRepository.class);
    private final UserPermissionRepository userPerms = mock(UserPermissionRepository.class);
    private final ScreenAccessService svc = new ScreenAccessService(roles, rolePerms, userPerms);

    private User user(String role) {
        return User.builder().userId(1).role(role).scope("ORGANISATION").build();
    }

    private void stubRole(String code, String scope, ScreenAccess level) {
        Role r = Role.builder().roleId(7).code(code).name(code).defaultScope(scope)
            .isSystem(true).isActive(true).build();
        when(roles.findByCode(code)).thenReturn(Optional.of(r));
        List<RolePermission> rows = new ArrayList<>();
        for (Screen s : Screen.values()) {
            rows.add(RolePermission.builder().roleId(7).resource(s.name()).accessLevel(level.name()).build());
        }
        when(rolePerms.findByRoleId(7)).thenReturn(rows);
    }

    @Test
    void adminSeesAndWritesEverything() {
        User u = user(AppRole.TENANT_ADMIN);
        assertTrue(svc.canView(u, Screen.OBLIGATIONS));
        assertTrue(svc.canWrite(u, Screen.SETTINGS));
        assertTrue(svc.isAdmin(u));
    }

    @Test
    void analystRoleDefaultsToViewAndWrite() {
        stubRole(AppRole.ANALYST, "ORGANISATION", ScreenAccess.WRITE);
        User u = user(AppRole.ANALYST);
        assertTrue(svc.canView(u, Screen.OBLIGATIONS));
        assertTrue(svc.canWrite(u, Screen.OBLIGATIONS));
    }

    @Test
    void viewerRoleIsReadOnly() {
        stubRole(AppRole.VIEWER, "ORGANISATION", ScreenAccess.READ);
        User u = user(AppRole.VIEWER);
        assertTrue(svc.canView(u, Screen.OBLIGATIONS));
        assertFalse(svc.canWrite(u, Screen.OBLIGATIONS));
    }

    @Test
    void explicitOverrideHidesAScreen() {
        stubRole(AppRole.DEPARTMENT_VIEW, "DEPARTMENT", ScreenAccess.WRITE);
        when(userPerms.findByUserId(1)).thenReturn(List.of(
            UserPermission.builder().userId(1).resource("CONTROLS").accessLevel("NONE").build()));
        User u = user(AppRole.DEPARTMENT_VIEW);
        assertTrue(svc.canView(u, Screen.OBLIGATIONS));
        assertFalse(svc.canView(u, Screen.CONTROLS));
    }

    @Test
    void departmentScopeDefaultsToDepartment() {
        stubRole(AppRole.DEPARTMENT_VIEW, "DEPARTMENT", ScreenAccess.WRITE);
        assertEquals(Scope.DEPARTMENT, svc.defaultScopeForRole(AppRole.DEPARTMENT_VIEW));
    }
}
