package com.atheris.compliance.tenant.backend.modules.screening.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "screening_dataset_state")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ScreeningDatasetState {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long stateId;

    @Column(nullable = false, unique = true, length = 128)
    private String datasetCode;

    @Column(length = 255)
    private String label;

    @Column(length = 64)
    private String localVersion;

    @Builder.Default
    @Column(nullable = false)
    private Integer entryCount = 0;

    private Instant lastSyncedAt;

    @Builder.Default
    private Instant createdAt = Instant.now();
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
