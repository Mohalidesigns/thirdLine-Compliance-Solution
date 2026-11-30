package com.atheris.compliance.tenant.backend.modules.users.repository;

import com.atheris.compliance.tenant.backend.modules.users.entity.UserPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;

@Repository
public interface UserPermissionRepository extends JpaRepository<UserPermission, Integer> {
    List<UserPermission> findByUserId(Integer userId);

    List<UserPermission> findByUserIdIn(Collection<Integer> userIds);

    void deleteByUserId(Integer userId);
}
