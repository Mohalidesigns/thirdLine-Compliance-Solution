package com.atheris.compliance.tenant.backend.modules.users.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "user_permissions",
    uniqueConstraints = @UniqueConstraint(name = "uq_user_permission", columnNames = {"user_id", "resource"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPermission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer userPermissionId;
    @Column(nullable = false)
    private Integer userId;
    @Column(nullable = false)
    private String resource;
    @Column(name = "access_level", nullable = false)
    private String accessLevel;
    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
