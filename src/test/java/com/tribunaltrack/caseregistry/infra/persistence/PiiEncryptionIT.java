package com.tribunaltrack.caseregistry.infra.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.caseregistry.app.PiiBackfillService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.AadhaarRef;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.PanRef;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.shared.security.pii.PiiCipher;
import com.tribunaltrack.support.PostgresIntegrationTest;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * SEC-001 end-to-end proof against real PostgreSQL + Flyway + Hibernate: person PII
 * is stored as authenticated ciphertext, round-trips through the repository, rejects
 * tampering, and legacy plaintext is converted by the backfill without data loss.
 *
 * <p>All values are synthetic; no real PII or production key material is used.
 */
class PiiEncryptionIT extends PostgresIntegrationTest {

    private static final String AADHAAR = "234567890123";
    private static final String PAN = "ABCDE1234F";
    private static final String MOBILE = "+91 90000 00000";
    private static final String EMAIL = "pii.test@example.test";
    private static final String ADDRESS = "1 Synthetic Road, Testville";

    @Autowired private CaseRepository cases;
    @Autowired private PersonRepository persons;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PiiBackfillService backfill;

    @Test
    void persistedPiiRoundTripsAndIsUnreadableAtRest() {
        Long personId = createPerson();

        Person loaded = persons.findById(personId).orElseThrow();
        assertThat(loaded.aadhaar().value()).isEqualTo(AADHAAR);
        assertThat(loaded.pan().value()).isEqualTo(PAN);
        assertThat(loaded.contactInfo().mobileNumber()).isEqualTo(MOBILE);
        assertThat(loaded.contactInfo().email()).isEqualTo(EMAIL);
        assertThat(loaded.address().value()).isEqualTo(ADDRESS);

        Map<String, Object> raw = jdbc.queryForMap(
                "SELECT aadhaar_number, pan_number, mobile_number, email, address "
                        + "FROM persons WHERE id = ?", personId);
        assertThat((String) raw.get("aadhaar_number")).startsWith(PiiCipher.PREFIX).doesNotContain(AADHAAR);
        assertThat((String) raw.get("pan_number")).startsWith(PiiCipher.PREFIX).doesNotContain(PAN);
        assertThat((String) raw.get("mobile_number")).startsWith(PiiCipher.PREFIX).doesNotContain("90000");
        assertThat((String) raw.get("email")).startsWith(PiiCipher.PREFIX).doesNotContain("pii.test@example.test");
        assertThat((String) raw.get("address")).startsWith(PiiCipher.PREFIX).doesNotContain("Synthetic Road");
    }

    @Test
    void tamperedCiphertextIsRejectedOnRead() {
        Long personId = createPerson();
        String stored = jdbc.queryForObject(
                "SELECT aadhaar_number FROM persons WHERE id = ?", String.class, personId);

        jdbc.update("UPDATE persons SET aadhaar_number = ? WHERE id = ?",
                tamper(stored), personId);

        // Hibernate wraps a converter failure, but the value must never be returned as
        // valid plaintext; the root cause is the GCM authentication-tag failure.
        assertThatThrownBy(() -> persons.findById(personId))
                .isInstanceOf(RuntimeException.class)
                .hasRootCauseInstanceOf(javax.crypto.AEADBadTagException.class);
    }

    @Test
    void legacyPlaintextIsReadableThenEncryptedByBackfillWithoutLoss() {
        Long personId = createPerson();

        // Simulate a pre-encryption row by writing plaintext directly.
        jdbc.update("UPDATE persons SET aadhaar_number = ?, address = ? WHERE id = ?",
                AADHAAR, ADDRESS, personId);

        Person legacyRead = persons.findById(personId).orElseThrow();
        assertThat(legacyRead.aadhaar().value()).isEqualTo(AADHAAR);
        assertThat(legacyRead.address().value()).isEqualTo(ADDRESS);

        int converted = backfill.encryptLegacyPersonPii();
        assertThat(converted).isGreaterThanOrEqualTo(2);

        assertThat(jdbc.queryForObject(
                        "SELECT aadhaar_number FROM persons WHERE id = ?", String.class, personId))
                .startsWith(PiiCipher.PREFIX);
        assertThat(jdbc.queryForObject(
                        "SELECT address FROM persons WHERE id = ?", String.class, personId))
                .startsWith(PiiCipher.PREFIX);

        Person afterBackfill = persons.findById(personId).orElseThrow();
        assertThat(afterBackfill.aadhaar().value()).isEqualTo(AADHAAR);
        assertThat(afterBackfill.address().value()).isEqualTo(ADDRESS);

        // Idempotent: a second run must not convert already-encrypted values again.
        String before = jdbc.queryForObject(
                "SELECT aadhaar_number FROM persons WHERE id = ?", String.class, personId);
        backfill.encryptLegacyPersonPii();
        assertThat(jdbc.queryForObject(
                        "SELECT aadhaar_number FROM persons WHERE id = ?", String.class, personId))
                .isEqualTo(before);
    }

    @Test
    void repositoryLookupsByCaseStillWorkWithEncryptedColumns() {
        Long caseId = cases.save(newCase()).id();
        Person saved = persons.save(Person.record(
                caseId, PersonName.of("Synthetic Person"), Address.of(ADDRESS),
                ContactInfo.of(MOBILE, EMAIL), AadhaarRef.of(AADHAAR), PanRef.of(PAN)));

        assertThat(persons.findById(saved.id())).isPresent();
        assertThat(persons.findByCaseId(caseId))
                .extracting(Person::id)
                .contains(saved.id());
    }

    private Long createPerson() {
        Long caseId = cases.save(newCase()).id();
        Person person = Person.record(
                caseId, PersonName.of("Synthetic Person"), Address.of(ADDRESS),
                ContactInfo.of(MOBILE, EMAIL), AadhaarRef.of(AADHAAR), PanRef.of(PAN));
        return persons.save(person).id();
    }

    private static Case newCase() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        return Case.register(
                FirIdentifier.of("FIR-PII-" + unique, LocalDate.now(), "PS-PII-" + unique, "166"),
                LocalDate.now().minusDays(10),
                null,
                "Synthetic accident place",
                NatureOfAccident.INJURY);
    }

    private static String tamper(String stored) {
        String body = stored.substring(PiiCipher.PREFIX.length());
        int index = body.length() / 2;
        char original = body.charAt(index);
        char replacement = original == 'A' ? 'B' : 'A';
        return PiiCipher.PREFIX + body.substring(0, index) + replacement + body.substring(index + 1);
    }
}
