package com.atheris.compliance.intelligence.backend.modules.screenlists.service;

import com.atheris.compliance.intelligence.backend.modules.screenlists.dto.NormalizedEntry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FollowTheMoneyParserTest {

    private final FollowTheMoneyParser parser = new FollowTheMoneyParser(new ObjectMapper());

    @Test
    void parsesAddModDelOps() {
        String body = """
            {"op": "ADD", "entity": {"id": "NK-1", "schema": "Person", "caption": "John Doe", "properties": {"name": ["John Doe", "Johnny"]}}}
            {"op": "MOD", "entity": {"id": "NK-1", "schema": "Person", "caption": "John Doe", "properties": {"name": ["John Doe"]}}}
            {"op": "DEL", "entity": {"id": "NK-2"}}
            """;
        List<FollowTheMoneyParser.DeltaOp> ops = parser.parseDelta(body);
        assertThat(ops).hasSize(3);
        assertThat(ops.get(0).op()).isEqualTo("ADD");
        assertThat(ops.get(0).entry().getName()).isEqualTo("John Doe");
        assertThat(ops.get(2).op()).isEqualTo("DEL");
        assertThat(ops.get(2).entry()).isNull();
    }

    @Test
    void normalizeKeepsAliasesWithoutPrimary() {
        ObjectMapper m = new ObjectMapper();
        try {
            var node = m.readTree("{\"id\":\"X\",\"schema\":\"Company\",\"caption\":\"Acme Ltd\",\"properties\":{\"name\":[\"Acme Ltd\",\"ACME\"]}}");
            NormalizedEntry e = parser.normalize(node);
            assertThat(e.getExternalId()).isEqualTo("X");
            assertThat(e.getName()).isEqualTo("Acme Ltd");
            assertThat(e.getAliases()).containsExactly("ACME");
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void extractsNamePartsReferenceAndReason() {
        ObjectMapper m = new ObjectMapper();
        try {
            var node = m.readTree("{\"id\":\"nigsac-nliswi-24-1040\",\"schema\":\"Person\",\"caption\":\"BABANGIDA MUHAMMED ADAMU HAMMAJAM\"," +
                "\"properties\":{\"name\":[\"BABANGIDA MUHAMMED ADAMU HAMMAJAM\"],\"firstName\":[\"BABANGIDA\"],\"middleName\":[\"MUHAMMED ADAMU\"],\"lastName\":[\"HAMMAJAM\"]," +
                "\"birthDate\":[\"1990-01-01\"],\"birthPlace\":[\"Kano\"],\"phone\":[\"0803\"],\"nationality\":[\"ng\"]," +
                "\"notes\":[\"NLISWi.24 - BABANGIDA DOB: 01-01-1990 Address: 12 Main St, Kano Phone: 0803 Reason for designation: involved in terrorism financing\"]}}");
            NormalizedEntry e = parser.normalize(node);
            assertThat(e.getFirstName()).isEqualTo("BABANGIDA");
            assertThat(e.getMiddleName()).isEqualTo("MUHAMMED ADAMU");
            assertThat(e.getLastName()).isEqualTo("HAMMAJAM");
            assertThat(e.getBirthPlaces()).containsExactly("Kano");
            assertThat(e.getPhoneNumbers()).containsExactly("0803");
            assertThat(e.getAddresses()).containsExactly("12 Main St, Kano");
            assertThat(e.getNationality()).containsExactly("ng");
            assertThat(e.getReferenceNo()).isEqualTo("NLISWi.24");
            assertThat(e.getReason()).isEqualTo("involved in terrorism financing");
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void listingDateFromCreatedAt() {
        ObjectMapper m = new ObjectMapper();
        try {
            var node = m.readTree("{\"id\":\"unsc-1\",\"schema\":\"Person\",\"caption\":\"John\",\"properties\":{\"name\":[\"John\"],\"createdAt\":[\"2001-01-25\"]}}");
            NormalizedEntry e = parser.normalize(node);
            assertThat(e.getListingDate()).isEqualTo(java.time.Instant.parse("2001-01-25T00:00:00Z"));
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void listingDateFallsBackToFirstSeen() {
        ObjectMapper m = new ObjectMapper();
        try {
            var node = m.readTree("{\"id\":\"nigsac-1\",\"schema\":\"Person\",\"caption\":\"John\",\"first_seen\":\"2026-11-13T17:32:03\",\"properties\":{\"name\":[\"John\"]}}");
            NormalizedEntry e = parser.normalize(node);
            assertThat(e.getListingDate()).isEqualTo(java.time.Instant.parse("2026-11-13T17:32:03Z"));
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Test
    void extractsEntityIncorporationAndUnPositionTitle() {
        ObjectMapper m = new ObjectMapper();
        try {
            var entity = m.readTree("{\"id\":\"nigsac-1\",\"schema\":\"LegalEntity\",\"caption\":\"ABBAL BAKO\"," +
                "\"first_seen\":\"2026-06-19T03:27:02\",\"properties\":{\"name\":[\"ABBAL BAKO\"]," +
                "\"registrationNumber\":[\"BN: 2323328\"],\"incorporationDate\":[\"2014-01-01\"]}}");
            NormalizedEntry ent = parser.normalize(entity);
            assertThat(ent.getRegistrationNumber()).isEqualTo("BN: 2323328");
            assertThat(ent.getIncorporationDate()).isEqualTo(java.time.Instant.parse("2014-01-01T00:00:00Z"));

            var person = m.readTree("{\"id\":\"unsc-1\",\"schema\":\"Person\",\"caption\":\"HAMDULLAH ALLAH NOOR\"," +
                "\"properties\":{\"name\":[\"HAMDULLAH ALLAH NOOR\"],\"title\":[\"Maulavi\"],\"position\":[\"Repatriation Attache\"]}}");
            NormalizedEntry p = parser.normalize(person);
            assertThat(p.getTitle()).isEqualTo("Maulavi");
            assertThat(p.getPosition()).isEqualTo("Repatriation Attache");
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
