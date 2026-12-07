package com.atheris.compliance.tenant.backend.shared.platform.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class PlatformSanctionsSync {
    private String datasetCode;
    private String latestVersion;
    private boolean fullRequired;
    private List<DeltaOp> deltas;
    private List<Entry> entries;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DeltaOp {
        private String version;
        private String op;
        private String externalId;
        private Entry entry;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Entry {
        private String externalId;
        private String schemaType;
        private String caption;
        private String name;
        private String firstName;
        private String middleName;
        private String lastName;
        private String position;
        private String title;
        private String registrationNumber;
        private Instant incorporationDate;
        private List<String> aliases;
        private List<String> countries;
        private List<String> nationality;
        private List<String> birthDates;
        private List<String> birthPlaces;
        private List<String> addresses;
        private List<String> phoneNumbers;
        private List<String> identifiers;
        private List<String> topics;
        private List<String> programs;
        private String reason;
        private String comments;
        private String pressRelease;
        private String narrativeSummary;
        private String birthCountry;
        private String birthCity;
        private Instant sanctionDate;
        private String referenceNo;
        private Instant listingDate;
        private String authority;
        private String sourceUrl;
        private String datasetVersion;
    }
}
