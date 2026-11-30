package com.atheris.compliance.tenant.backend.modules.users.repository;

import com.atheris.compliance.tenant.backend.modules.users.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Integer> {
    Optional<Role> findByCode(String code);

    Optional<Role> findByCodeAndIsActiveTrue(String code);

    boolean existsByCode(String code);

    List<Role> findByIsActiveTrueOrderByNameAsc();
}
