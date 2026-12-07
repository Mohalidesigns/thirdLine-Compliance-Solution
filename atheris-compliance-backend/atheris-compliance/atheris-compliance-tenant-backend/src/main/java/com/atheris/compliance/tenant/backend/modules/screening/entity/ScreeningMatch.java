package com.atheris.compliance.tenant.backend.modules.screening.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "screening_match")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ScreeningMatch {

    public static final String DISPOSITION_UNRESOLVED = "UNRESOLVED";
    public static final String DISPOSITION_CONFIRMED_MATCH = "CONFIRMED_MATCH";
    public static final String DISPOSITION_CONFIRMED_MISMATCH = "CONFIRMED_MISMATCH";
    public static final String MATCHED_ON_NAME = "NAME";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long matchId;

    @Column(nullable = false)
    private Long monitoredEntityId;

    @Column(nullable = false, length = 128)
    private String datasetCode;

    @Column(nullable = false, length = 255)
    private String externalId;

    @Column(length = 500)
    private String matchedName;

    @Column(length = 64)
    private String schemaType;

    @Column(length = 64)
    private String datasetVersion;

    @Builder.Default
    @Column(nullable = false, length = 64)
    private String matchedOn = MATCHED_ON_NAME;

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String disposition = DISPOSITION_UNRESOLVED;

    private Integer reviewedByUserId;
    private Instant reviewedAt;

    @Column(columnDefinition = "text")
    private String notes;

    @Builder.Default
    private Instant createdAt = Instant.now();
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
