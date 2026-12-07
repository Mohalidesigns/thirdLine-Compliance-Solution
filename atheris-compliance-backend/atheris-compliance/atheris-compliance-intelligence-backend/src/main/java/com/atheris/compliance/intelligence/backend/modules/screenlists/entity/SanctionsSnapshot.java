package com.atheris.compliance.intelligence.backend.modules.screenlists.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "sanctions_snapshot")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SanctionsSnapshot {

    public static final String KIND_FULL = "FULL";
    public static final String KIND_DELTA = "DELTA";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long snapshotId;

    @Column(nullable = false)
    private Long datasetId;

    @Column(nullable = false, length = 64)
    private String version;

    @Column(length = 128)
    private String checksum;

    private Integer entityCount;

    @Builder.Default
    @Column(nullable = false, length = 16)
    private String kind = KIND_FULL;

    private Instant publishedAt;

    @Builder.Default
    private Instant fetchedAt = Instant.now();

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String status = "COMPLETED";
}
