package com.atheris.compliance.tenant.backend.modules.sources.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "compliance_sources")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ComplianceSource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long sourceId;

    @Column(nullable = false)
    private String kind;

    private String code;

    @Column(nullable = false, columnDefinition = "text")
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Column(columnDefinition = "text")
    private String issuer;

    private String jurisdiction;
    private String versionLabel;

    @Column(columnDefinition = "text")
    private String sourceUrl;

    private Long regulationId;

    @Builder.Default
    private Boolean isInternal = false;

    @Builder.Default
    private String status = "Active";

    private Integer createdByUserId;

    private Instant createdAt;
    private Instant updatedAt;

    @PrePersist void onCreate() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
