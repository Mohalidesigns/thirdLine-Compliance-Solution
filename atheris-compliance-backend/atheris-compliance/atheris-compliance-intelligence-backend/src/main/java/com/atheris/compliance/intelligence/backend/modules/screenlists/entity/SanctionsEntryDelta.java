package com.atheris.compliance.intelligence.backend.modules.screenlists.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "sanctions_entry_delta")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SanctionsEntryDelta {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long deltaId;

    @Column(nullable = false)
    private Long datasetId;

    @Column(nullable = false, length = 64)
    private String version;

    @Column(nullable = false, length = 8)
    private String op;

    @Column(nullable = false, length = 255)
    private String externalId;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
