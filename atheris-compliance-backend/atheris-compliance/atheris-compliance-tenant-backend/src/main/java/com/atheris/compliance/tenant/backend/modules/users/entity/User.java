package com.atheris.compliance.tenant.backend.modules.users.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer userId;
    @Column(nullable = false, unique = true)
    private String email;
    @Column(nullable = false)
    private String fullName;
    private String jobTitle;
    private String department;
    private String passwordHash;
    @Column(nullable = false)
    private String role;
    @Builder.Default
    private String scope = "ORGANISATION";
    private Integer managerUserId;
    @Builder.Default
    private Boolean isActive = true;
    @Builder.Default
    private Boolean emailVerified = false;
    @Builder.Default
    private String inviteStatus = "pending";
    @Builder.Default
    private Boolean mfaEnabled = false;
    private String mfaSecret;
    /** A local-admin escape hatch for LDAP tenants — can sign in without the directory. */
    @Builder.Default
    private Boolean isBreakGlass = false;
    @Builder.Default
    private Integer failedLoginAttempts = 0;
    private Instant lockedUntil;
    private Integer invitedByUserId;
    private Instant invitedAt;
    private Instant lastLoginAt;
    private String lastLoginIp;
    private Instant passwordChangedAt;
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
