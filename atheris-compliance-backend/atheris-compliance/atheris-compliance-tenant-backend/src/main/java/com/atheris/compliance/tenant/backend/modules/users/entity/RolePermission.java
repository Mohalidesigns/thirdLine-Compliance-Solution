package com.atheris.compliance.tenant.backend.modules.users.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "role_permissions",
    uniqueConstraints = @UniqueConstraint(name = "uq_role_permission", columnNames = {"role_id", "resource"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolePermission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer rolePermissionId;
    @Column(nullable = false)
    private Integer roleId;
    @Column(nullable = false)
    private String resource;
    @Column(name = "access_level", nullable = false)
    private String accessLevel;
}
