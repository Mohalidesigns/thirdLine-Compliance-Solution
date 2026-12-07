package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.NormalizedEntry;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class FollowTheMoneyParser {

    /** Only these FtM schemas are screenable targets; everything else is a sub-entity (Address/Passport/Identification/Sanction). */
    private static final Set<String> TARGET_SCHEMAS = Set.of(
        "Person", "LegalEntity", "Company", "Organization", "Vessel", "Airplane");

    private static final List<String> IDENTIFIER_FIELDS = List.of(
        "idNumber", "passportNumber", "registrationNumber", "taxNumber", "imoNumber", "mmsi",
        "leiCode", "innCode", "ogrnCode", "vatCode", "callSign", "crsNumber", "nationalId", "bic");

    private static final Pattern REFERENCE = Pattern.compile("\\bNL[A-Z]{2,5}[a-z]?\\.[0-9]+\\b");
    private static final Pattern REASON = Pattern.compile("reason for designation\\s*:?\\s*", Pattern.CASE_INSENSITIVE);

    private final ObjectMapper mapper;

    public record DeltaOp(String op, String externalId, NormalizedEntry entry) {}

    public boolean isTarget(String schema) {
        return schema != null && TARGET_SCHEMAS.contains(schema);
    }

    public List<DeltaOp> parseDelta(String body) {
        List<DeltaOp> ops = new ArrayList<>();
        for (String line : body.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            try {
                JsonNode root = mapper.readTree(t);
                String op = root.path("op").asText(null);
                JsonNode entity = root.path("entity");
                String id = entity.path("id").asText(null);
                if (op == null || id == null) continue;
                NormalizedEntry e = "DEL".equals(op) ? null : normalize(entity);
                ops.add(new DeltaOp(op, id, e));
            } catch (Exception ignored) {
            }
        }
        return ops;
    }

    public List<NormalizedEntry> parseEntities(String body) {
        List<NormalizedEntry> out = new ArrayList<>();
        for (String line : body.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            try {
                NormalizedEntry n = normalize(mapper.readTree(t));
                if (n != null) out.add(n);
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    /** Normalize a target entity, folding in its aliases/countries/DOB/identifiers. Returns null for sub-entities. */
    public NormalizedEntry normalize(JsonNode entity) {
        String id = entity.path("id").asText(null);
        String schema = entity.path("schema").asText(null);
        if (id == null || !isTarget(schema)) return null;

        JsonNode props = entity.path("properties");
        String caption = text(entity.path("caption"));
        List<String> names = strings(props.path("name"));
        if (names.isEmpty() && caption != null) names.add(caption);
        String primary = caption != null && !caption.isBlank() ? caption : (names.isEmpty() ? null : names.get(0));

        Set<String> aliases = new LinkedHashSet<>();
        for (String n : names) if (n != null && !n.equalsIgnoreCase(primary)) aliases.add(n);
        for (String key : List.of("alias", "weakAlias", "previousName")) {
            for (String a : strings(props.path(key))) if (!a.equalsIgnoreCase(primary)) aliases.add(a);
        }

        Set<String> countries = new LinkedHashSet<>(strings(props.path("nationality")));
        countries.addAll(strings(props.path("country")));
        countries.addAll(strings(props.path("jurisdiction")));

        Set<String> ids = new LinkedHashSet<>();
        for (String f : IDENTIFIER_FIELDS) ids.addAll(strings(props.path(f)));

        List<String> notes = strings(props.path("notes"));
        String rawNote = notes.isEmpty() ? null : notes.get(0);
        String reason = extractReason(rawNote);
        String referenceNo = extractReference(id, caption, rawNote);

        List<String> addresses = strings(props.path("address"));
        if (addresses.isEmpty()) {
            String fromNote = extractSegment(rawNote, "Address:");
            if (fromNote != null) addresses.add(fromNote);
        }

        Map<String, Object> raw = mapper.convertValue(entity, new TypeReference<LinkedHashMap<String, Object>>() {});

        return NormalizedEntry.builder()
            .externalId(id)
            .schemaType(schema)
            .caption(caption)
            .name(primary)
            .firstName(text(props.path("firstName")))
            .middleName(text(props.path("middleName")))
            .lastName(text(props.path("lastName")))
            .position(text(props.path("position")))
            .title(text(props.path("title")))
            .registrationNumber(text(props.path("registrationNumber")))
            .incorporationDate(parseDate(text(props.path("incorporationDate"))))
            .aliases(new ArrayList<>(aliases))
            .countries(new ArrayList<>(countries))
            .nationality(strings(props.path("nationality")))
            .birthDates(strings(props.path("birthDate")))
            .birthPlaces(strings(props.path("birthPlace")))
            .addresses(addresses)
            .phoneNumbers(strings(props.path("phone")))
            .identifiers(new ArrayList<>(ids))
            .topics(strings(props.path("topics")))
            .programs(strings(props.path("programId")))
            .reason(reason)
            .referenceNo(referenceNo)
            .listingDate(firstNonNull(
                parseDate(text(props.path("createdAt"))),
                parseInstant(entity.path("first_seen").asText(null))))
            .lastChange(parseInstant(entity.path("last_change").asText(null)))
            .raw(raw)
            .build();
    }

    private String extractReason(String note) {
        if (note == null) return null;
        Matcher m = REASON.matcher(note);
        if (m.find()) return note.substring(m.end()).trim();
        return note.trim();
    }

    private String extractSegment(String note, String marker) {
        if (note == null) return null;
        int start = note.toLowerCase().indexOf(marker.toLowerCase());
        if (start < 0) return null;
        String rest = note.substring(start + marker.length()).trim();
        for (String stop : List.of("Reason for designation", "Phone:", "DOB:", "ID:", "BVN:", "RC:", "Date of Registration")) {
            int idx = rest.toLowerCase().indexOf(stop.toLowerCase());
            if (idx > 0) rest = rest.substring(0, idx).trim();
        }
        return rest.isBlank() ? null : rest;
    }

    private Instant firstNonNull(Instant a, Instant b) {
        return a != null ? a : b;
    }

    private String extractReference(String externalId, String caption, String reason) {
        for (String candidate : new String[]{reason, caption, externalId}) {
            if (candidate == null) continue;
            Matcher m = REFERENCE.matcher(candidate);
            if (m.find()) return m.group();
        }
        return null;
    }

    public String reasonOf(JsonNode entity) {
        List<String> notes = strings(entity.path("properties").path("notes"));
        return notes.isEmpty() ? null : notes.get(0);
    }

    /** The target entity id a sub-entity belongs to (Sanction.entity, Identification.holder, Address/Passport entity refs). */
    public String parentTargetId(JsonNode entity) {
        JsonNode props = entity.path("properties");
        for (String f : List.of("entity", "holder", "owner", "subject")) {
            String v = text(props.path(f));
            if (v != null) return v;
        }
        return null;
    }

    public String schemaOf(JsonNode entity) {
        return entity.path("schema").asText(null);
    }

    public String idOf(JsonNode entity) {
        return entity.path("id").asText(null);
    }

    public String authorityOf(JsonNode entity) {
        return text(entity.path("properties").path("authority"));
    }

    public Instant listingDateOf(JsonNode entity) {
        return parseInstant(text(entity.path("properties").path("listingDate")));
    }

    public JsonNode read(String line) {
        try {
            return mapper.readTree(line);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> strings(JsonNode arr) {
        List<String> out = new ArrayList<>();
        if (arr != null && arr.isArray()) {
            for (JsonNode n : arr) {
                String v = n.asText(null);
                if (v != null && !v.isBlank()) out.add(v);
            }
        } else if (arr != null && arr.isTextual()) {
            String v = arr.asText();
            if (!v.isBlank()) out.add(v);
        }
        return out;
    }

    private String text(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        if (node.isArray()) return node.isEmpty() ? null : node.get(0).asText(null);
        String v = node.asText(null);
        return v == null || v.isBlank() ? null : v;
    }

    private Instant parseInstant(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Instant.parse(s);
        } catch (Exception e) {
            try {
                return java.time.LocalDateTime.parse(s).atZone(ZoneOffset.UTC).toInstant();
            } catch (Exception e2) {
                return null;
            }
        }
    }

    private Instant parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return LocalDate.parse(s.substring(0, 10)).atStartOfDay(ZoneOffset.UTC).toInstant();
        } catch (Exception e) {
            return null;
        }
    }
}
