package com.atheris.compliance.tenant.backend.modules.screening.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "monitored_entity")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class MonitoredEntity {

    public static final String TYPE_PERSON = "PERSON";
    public static final String TYPE_ORGANISATION = "ORGANISATION";
    public static final String STATUS_MONITORED = "MONITORED";
    public static final String STATUS_ARCHIVED = "ARCHIVED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long entityId;

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String entityType = TYPE_PERSON;

    @Column(nullable = false, length = 500)
    private String name;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> aliases;

    @Column(length = 64)
    private String country;

    @Column(length = 32)
    private String birthDate;

    @Column(length = 128)
    private String registrationNo;

    private Integer stakeholderId;

    @Column(columnDefinition = "text")
    private String notes;

    @Builder.Default
    @Column(nullable = false, length = 32)
    private String status = STATUS_MONITORED;

    private Instant lastScreenedAt;

    private Integer createdByUserId;

    @Builder.Default
    private Instant createdAt = Instant.now();
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
