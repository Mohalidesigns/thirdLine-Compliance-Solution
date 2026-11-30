package com.atheris.compliance.tenant.backend.modules.users.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "roles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Role {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer roleId;
    @Column(nullable = false, unique = true)
    private String code;
    @Column(nullable = false)
    private String name;
    private String description;
    @Column(name = "default_scope", nullable = false)
    @Builder.Default
    private String defaultScope = "ORGANISATION";
    @Column(name = "is_system", nullable = false)
    @Builder.Default
    private Boolean isSystem = false;
    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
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
