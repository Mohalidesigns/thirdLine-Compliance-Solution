package com.atheris.compliance.intelligence.backend.modules.screenlists.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "sanctions_dataset")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SanctionsDataset {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long datasetId;

    @Column(nullable = false)
    private Long providerId;

    @Column(nullable = false, unique = true, length = 128)
    private String code;

    @Column(nullable = false, length = 255)
    private String label;

    @Column(length = 64)
    private String country;

    @Column(length = 255)
    private String authority;

    @Column(length = 1000)
    private String sourceUrl;

    @Builder.Default
    @Column(nullable = false)
    private Boolean enabled = true;

    @Builder.Default
    @Column(nullable = false)
    private Integer refreshMinutes = 360;

    @Builder.Default
    private Instant createdAt = Instant.now();
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
