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
import com.atheris.compliance.tenant.backend.shared.rbac.ScreenCatalog;
import com.atheris.compliance.tenant.backend.shared.util.AppRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ScreenAccessService {

    private final RoleRepository roles;
    private final RolePermissionRepository rolePerms;
    private final UserPermissionRepository userPermissions;
    private final Map<String, Map<Screen, ScreenAccess>> cache = new ConcurrentHashMap<>();

    public boolean isAdmin(User user) {
        return user != null && AppRole.TENANT_ADMIN.equals(user.getRole());
    }

    public void evictAll() {
        cache.clear();
    }

    public void evictRole(String code) {
        cache.remove(code);
    }

    private Map<Screen, ScreenAccess> roleMatrix(String role) {
        if (role == null) return filled(ScreenAccess.NONE);
        return cache.computeIfAbsent(role, code -> {
            if (AppRole.TENANT_ADMIN.equals(code)) return filled(ScreenAccess.WRITE);
            Role r = roles.findByCode(code).orElse(null);
            if (r == null || !Boolean.TRUE.equals(r.getIsActive())) return filled(ScreenAccess.NONE);
            Map<Screen, ScreenAccess> m = filled(ScreenAccess.NONE);
            for (RolePermission p : rolePerms.findByRoleId(r.getRoleId())) {
                Screen s = ScreenCatalog.byKey(p.getResource());
                if (s != null) m.put(s, ScreenAccess.from(p.getAccessLevel()));
            }
            return m;
        });
    }

    public Map<Screen, ScreenAccess> defaultsForRole(String role) {
        return new EnumMap<>(roleMatrix(role));
    }

    public Scope defaultScopeForRole(String role) {
        Role r = roles.findByCode(role).orElse(null);
        return r != null ? Scope.from(r.getDefaultScope()) : Scope.ORGANISATION;
    }

    public Map<Screen, ScreenAccess> effective(User user) {
        return effective(user, userPermissions.findByUserId(user.getUserId()));
    }

    public Map<Screen, ScreenAccess> effective(User user, List<UserPermission> rows) {
        if (isAdmin(user)) return filled(ScreenAccess.WRITE);
        Map<Screen, ScreenAccess> m = new EnumMap<>(roleMatrix(user.getRole()));
        if (rows != null) {
            for (UserPermission p : rows) {
                Screen s = ScreenCatalog.byKey(p.getResource());
                if (s != null) m.put(s, ScreenAccess.from(p.getAccessLevel()));
            }
        }
        return m;
    }

    public Map<String, String> effectiveKeys(User user) {
        Map<String, String> out = new LinkedHashMap<>();
        effective(user).forEach((s, a) -> out.put(s.name(), a.name()));
        return out;
    }

    public ScreenAccess accessFor(User user, Screen screen) {
        if (user == null) return ScreenAccess.NONE;
        return effective(user).getOrDefault(screen, ScreenAccess.NONE);
    }

    public boolean canView(User user, Screen screen) {
        return isAdmin(user) || accessFor(user, screen).canRead();
    }

    public boolean canWrite(User user, Screen screen) {
        return isAdmin(user) || accessFor(user, screen).canWrite();
    }

    private static Map<Screen, ScreenAccess> filled(ScreenAccess access) {
        Map<Screen, ScreenAccess> m = new EnumMap<>(Screen.class);
        for (Screen s : Screen.values()) m.put(s, access);
        return m;
    }
}
