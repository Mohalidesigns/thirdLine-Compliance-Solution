package com.atheris.compliance.tenant.backend.modules.screening.dto;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class ScreeningEntryItem {
    private Long entryId;
    private String datasetCode;
    private String datasetLabel;
    private String externalId;
    private String schemaType;
    private String name;
    private String caption;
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
    @Builder.Default
    private boolean monitored = false;
}
