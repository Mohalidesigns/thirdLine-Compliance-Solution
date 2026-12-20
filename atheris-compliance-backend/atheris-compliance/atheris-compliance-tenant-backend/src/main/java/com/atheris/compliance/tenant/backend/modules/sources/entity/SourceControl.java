package com.atheris.compliance.tenant.backend.modules.sources.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "source_controls")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SourceControl {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sourceId;

    @Column(nullable = false)
    private Integer controlId;

    private Instant createdAt;

    @PrePersist void onCreate() { createdAt = Instant.now(); }
}
