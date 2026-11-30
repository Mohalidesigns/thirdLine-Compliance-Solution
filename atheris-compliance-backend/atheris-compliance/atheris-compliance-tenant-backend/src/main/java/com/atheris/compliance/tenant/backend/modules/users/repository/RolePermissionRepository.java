package com.atheris.compliance.tenant.backend.modules.users.repository;

import com.atheris.compliance.tenant.backend.modules.users.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;

@Repository
public interface RolePermissionRepository extends JpaRepository<RolePermission, Integer> {
    List<RolePermission> findByRoleId(Integer roleId);

    List<RolePermission> findByRoleIdIn(Collection<Integer> roleIds);

    void deleteByRoleId(Integer roleId);
}
