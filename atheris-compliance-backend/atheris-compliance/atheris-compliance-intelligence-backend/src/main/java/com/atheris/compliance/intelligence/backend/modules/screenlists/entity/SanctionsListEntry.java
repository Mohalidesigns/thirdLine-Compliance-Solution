package com.atheris.compliance.intelligence.backend.modules.screenlists.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "sanctions_list_entry")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SanctionsListEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long entryId;

    @Column(nullable = false)
    private Long datasetId;

    @Column(nullable = false, length = 255)
    private String externalId;

    @Column(length = 64)
    private String schemaType;

    @Column(length = 500)
    private String caption;

    @Column(columnDefinition = "text")
    private String name;

    @Column(length = 255)
    private String firstName;

    @Column(length = 255)
    private String middleName;

    @Column(length = 255)
    private String lastName;

    @Column(length = 255)
    private String position;

    @Column(length = 255)
    private String title;

    @Column(length = 255)
    private String registrationNumber;

    private Instant incorporationDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> aliases;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> countries;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> nationality;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> birthDates;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> birthPlaces;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> addresses;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> phoneNumbers;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> identifiers;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> topics;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> programs;

    @Column(columnDefinition = "text")
    private String reason;

    @Column(columnDefinition = "text")
    private String comments;

    @Column(columnDefinition = "text")
    private String pressRelease;

    @Column(columnDefinition = "text")
    private String narrativeSummary;

    @Column(length = 255)
    private String birthCountry;

    @Column(length = 255)
    private String birthCity;

    private Instant sanctionDate;

    @Column(length = 64)
    private String referenceNo;

    private Instant listingDate;

    @Column(length = 255)
    private String authority;

    @Column(length = 1000)
    private String sourceUrl;

    private Instant lastChange;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> raw;

    @Column(length = 64)
    private String datasetVersion;

    @Column(columnDefinition = "text")
    private String searchText;

    @Builder.Default
    private Instant updatedAt = Instant.now();
}
