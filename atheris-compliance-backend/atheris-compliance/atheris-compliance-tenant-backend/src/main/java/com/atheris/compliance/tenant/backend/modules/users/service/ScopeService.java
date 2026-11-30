package com.atheris.compliance.tenant.backend.modules.users.service;

import com.atheris.compliance.tenant.backend.modules.org.entity.Owner;
import com.atheris.compliance.tenant.backend.modules.org.repository.OwnerRepository;
import com.atheris.compliance.tenant.backend.modules.users.entity.User;
import com.atheris.compliance.tenant.backend.modules.users.repository.UserRepository;
import com.atheris.compliance.tenant.backend.shared.exception.ApiException;
import com.atheris.compliance.tenant.backend.shared.rbac.Scope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ScopeService {

    private final UserRepository users;
    private final OwnerRepository owners;

    public boolean inScope(Integer userId, Integer departmentId, Integer teamId) {
        if (userId == null) return true;
        User user = users.findById(userId).orElse(null);
        if (user == null) return true;
        Scope scope = Scope.from(user.getScope());
        if (scope == Scope.ORGANISATION) return true;
        if (departmentId == null && teamId == null) return true;
        Owner owner = owners.findFirstByUserId(userId).orElse(null);
        if (owner == null) return true;
        return switch (scope) {
            case DEPARTMENT, SELF -> departmentId != null && departmentId.equals(owner.getDepartmentId());
            case UNIT -> teamId != null && teamId.equals(owner.getTeamId());
            default -> true;
        };
    }

    public void requireInScope(Integer userId, Integer departmentId, Integer teamId) {
        if (!inScope(userId, departmentId, teamId))
            throw ApiException.forbidden("This item is outside your team scope.");
    }
}
