package com.tribunaltrack.caseregistry.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.tribunaltrack.caseregistry.app.*;
import com.tribunaltrack.caseregistry.domain.model.*;
import com.tribunaltrack.caseregistry.domain.repository.*;
import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.forms.app.FormCopyService;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormCopyRepository;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.*;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.PostgresIntegrationTest;
import com.tribunaltrack.support.TestPrincipals;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Real PostgreSQL locks, transaction callbacks, current JWT grants and HTTP boundaries. */
@SpringBootTest
@AutoConfigureMockMvc
class StakeholderHardeningIT extends PostgresIntegrationTest {
    @Autowired private StakeholderService stakeholders;
    @Autowired private CaseParticipantService assignments;
    @Autowired private StakeholderActivationService activations;
    @Autowired private CaseRepository cases;
    @Autowired private PersonRepository persons;
    @Autowired private CaseStakeholderRepository roles;
    @Autowired private CaseParticipantRepository participants;
    @Autowired private UserAdminService users;
    @Autowired private AccessTokenService tokens;
    @Autowired private FormCopyService routing;
    @Autowired private FormCopyRepository copies;
    @Autowired private FormSubmissionRepository forms;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    private User io;

    @BeforeEach
    void staff() {
        io = account("IO");
        authenticate(io);
    }

    @AfterEach
    void clear() { TestPrincipals.clear(); }

    @Test
    void concurrentOwnerRegistrationAllowsOneAndMultipleClaimantsRemainAllowed() throws Exception {
        long caseId = newCase();
        assertThat(race(
                () -> stakeholders.addStakeholder(caseId, "OWNER", details("Owner A")),
                () -> stakeholders.addStakeholder(caseId, "OWNER", details("Owner B"))))
                .containsExactlyInAnyOrder(true, false);
        assertThat(roles.findByCaseId(caseId)).hasSize(1);
        stakeholders.addStakeholder(caseId, "CLAIMANT", details("Claimant A"));
        stakeholders.addStakeholder(caseId, "CLAIMANT", details("Claimant B"));
        assertThat(roles.findByCaseId(caseId)).hasSize(3);
    }

    @Test
    void concurrentAssignmentsAndActivationCompeteForOneOwnerSlot() throws Exception {
        long caseId = newCase();
        long personId = verified(caseId, "OWNER").id();
        User first = account("OWNER");
        User second = account("OWNER");
        assertThat(race(
                () -> assignments.assign(caseId, first.id(), ParticipantRole.OWNER, null, personId, io.id()),
                () -> assignments.assign(caseId, second.id(), ParticipantRole.OWNER, null, personId, io.id())))
                .containsExactlyInAnyOrder(true, false);
        assertThat(participants.findByCaseId(caseId)).hasSize(1);

        long activationCase = newCase();
        long activationPerson = verified(activationCase, "OWNER").id();
        var issued = activations.initiate(activationCase, activationPerson, unique(), io.id());
        assertThat(race(
                () -> activations.activate(issued.code(), "plain passphrase"),
                () -> assignments.assign(activationCase, first.id(), ParticipantRole.OWNER,
                        null, activationPerson, io.id())))
                .containsExactlyInAnyOrder(true, false);
        assertThat(participants.findByCaseId(activationCase)).hasSize(1);
    }

    @Test
    void multipleClaimantAccountsMayBeAssignedAndEachActivationCodeIsSingleUseConcurrently() throws Exception {
        long caseId = newCase();
        for (int i = 0; i < 2; i++) {
            assignments.assign(caseId, account("CLAIMANT").id(), ParticipantRole.CLAIMANT, null,
                    verified(caseId, "CLAIMANT").id(), io.id());
        }
        var issued = activations.initiate(caseId, verified(caseId, "CLAIMANT").id(), unique(), io.id());
        assertThat(race(() -> activations.activate(issued.code(), "plain passphrase"),
                () -> activations.activate(issued.code(), "plain passphrase")))
                .containsExactlyInAnyOrder(true, false);
        assertThat(participants.findByCaseId(caseId)).hasSize(3);
    }

    @Test
    void activationRechecksVerificationAndPersistsThePasswordAttemptBudget() {
        long caseId = newCase();
        var person = verified(caseId, "OWNER");
        var issued = activations.initiate(caseId, person.id(), unique(), io.id());
        stakeholders.updatePerson(caseId, person.id(), details("Changed after issuance"));
        assertThatThrownBy(() -> activations.activate(issued.code(), "plain passphrase"))
                .isInstanceOf(ValidationException.class);
        stakeholders.verifyPerson(caseId, person.id(), io.id());
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> activations.activate(issued.code(), "weak"))
                    .isInstanceOf(ValidationException.class);
        }
        assertThat(jdbc.queryForObject("SELECT attempts FROM stakeholder_activations WHERE id=?",
                Integer.class, issued.activationId())).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT status FROM stakeholder_activations WHERE id=?",
                String.class, issued.activationId())).isEqualTo("REVOKED");
        assertThatThrownBy(() -> activations.activate(issued.code(), "plain passphrase"))
                .isInstanceOf(ValidationException.class);
        assertThat(participants.findByCaseId(caseId)).isEmpty();
    }

    @Test
    void legacyDuplicatesAndOldUnboundOwnerAssignmentsArePreservedAndBlockNewOwners() {
        long caseId = newCase();
        var owner = verified(caseId, "OWNER");
        var legacyPerson = persons.save(Person.record(caseId, PersonName.of("Legacy duplicate"),
                null, null, null, null));
        roles.save(CaseStakeholder.of(caseId, legacyPerson.id(), StakeholderRole.OWNER));
        var target = account("OWNER");
        assertThatThrownBy(() -> assignments.assign(caseId, target.id(), ParticipantRole.OWNER,
                null, owner.id(), io.id())).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> activations.initiate(caseId, owner.id(), unique(), io.id()))
                .isInstanceOf(ValidationException.class);
        assertThat(persons.findByCaseId(caseId)).hasSize(2);
        assertThat(roles.findByCaseId(caseId)).hasSize(2);

        long another = newCase();
        var current = verified(another, "OWNER");
        var legacy = participants.save(CaseParticipant.assign(another, target.id(),
                ParticipantRole.OWNER, null, io.id(), Instant.now()));
        assertThatThrownBy(() -> assignments.assign(another, account("OWNER").id(),
                ParticipantRole.OWNER, null, current.id(), io.id())).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> activations.initiate(another, current.id(), unique(), io.id()))
                .isInstanceOf(ValidationException.class);
        assertThat(participants.findByCaseId(another)).extracting(CaseParticipant::id).containsExactly(legacy.id());
    }

    @Test
    void existingJwtLosesCaseListAndDetailAccessWhenAccountRoleChanges() throws Exception {
        long caseId = newCase();
        var owner = account("OWNER");
        assignments.assign(caseId, owner.id(), ParticipantRole.OWNER, null,
                verified(caseId, "OWNER").id(), io.id());
        String token = tokens.issue(owner).value();
        TestPrincipals.clear();
        mvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        users.assignRole(owner.id(), "CLAIMANT");
        mvc.perform(get("/api/v1/cases").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void liveVerificationAndStakeholderRoleChangesInvalidateAnExistingAssignment() throws Exception {
        long caseId = newCase();
        var person = verified(caseId, "OWNER");
        var owner = account("OWNER");
        assignments.assign(caseId, owner.id(), ParticipantRole.OWNER, null, person.id(), io.id());
        String bearer = "Bearer " + tokens.issue(owner).value();
        stakeholders.updatePerson(caseId, person.id(), details("Amended identity"));
        TestPrincipals.clear();
        mvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", bearer))
                .andExpect(status().isForbidden());
        authenticate(io);
        stakeholders.verifyPerson(caseId, person.id(), io.id());
        TestPrincipals.clear();
        mvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", bearer))
                .andExpect(status().isOk());
        authenticate(io);
        stakeholders.removeRole(caseId, person.id(), "OWNER");
        TestPrincipals.clear();
        mvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", bearer))
                .andExpect(status().isForbidden());
        assertThat(participants.findByCaseId(caseId)).hasSize(1);
        assertThat(persons.findById(person.id())).isPresent();
    }

    @Test
    void copiesAreRecipientScopedIncludingPdfAndGrantNoCaseAccess() throws Exception {
        long caseId = newCase();
        var form = forms.save(FormSubmission.submit(caseId, FormNumber.VII, "{}", io.id(), Instant.now()));
        User owner = account("OWNER");
        User claimant = account("CLAIMANT");
        var ownerCopy = routing.route(form.id(), CopyRecipientKind.INTERNAL_USER, owner.id(), "Owner");
        var claimantCopy = routing.route(form.id(), CopyRecipientKind.INTERNAL_USER, claimant.id(), "Claimant");
        for (User recipient : List.of(owner, claimant)) {
            long ownCopy = recipient.id().equals(owner.id()) ? ownerCopy.id() : claimantCopy.id();
            long otherCopy = recipient.id().equals(owner.id()) ? claimantCopy.id() : ownerCopy.id();
            String bearer = "Bearer " + tokens.issue(recipient).value();
            TestPrincipals.clear();
            mvc.perform(get("/api/v1/copies/me").header("Authorization", bearer))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].id").value(ownCopy));
            mvc.perform(get("/api/v1/copies/" + ownCopy + "/pdf").header("Authorization", bearer))
                    .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                    .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray())
                            .startsWith("%PDF".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
            mvc.perform(get("/api/v1/copies/" + otherCopy + "/pdf").header("Authorization", bearer))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/cases/" + caseId).header("Authorization", bearer))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void routingIsConcurrentIdempotentAndJoinsTheSubmissionTransaction() throws Exception {
        long caseId = newCase();
        User claimant = account("CLAIMANT");
        assignments.assign(caseId, claimant.id(), ParticipantRole.CLAIMANT, null,
                verified(caseId, "CLAIMANT").id(), io.id());
        var tx = new TransactionTemplate(transactionManager);
        var form = tx.execute(status -> {
            var saved = forms.save(FormSubmission.submit(caseId, FormNumber.I, "{}", io.id(), Instant.now()));
            events.publishEvent(new FormSubmittedEvent(saved.id(), caseId, FormNumber.I));
            return saved;
        });
        assertThat(copies.findByFormSubmissionId(form.id())).hasSize(3);
        assertThat(race(() -> { routing.routeForSubmission(form.id()); return null; },
                () -> { routing.routeForSubmission(form.id()); return null; })).containsOnly(true);
        assertThat(copies.findByFormSubmissionId(form.id())).hasSize(3);
        assertThat(copies.findByRecipientUserId(claimant.id())).hasSize(1);

        long rollbackCase = newCase();
        long[] rolledBackId = new long[1];
        // A BEFORE_COMMIT routing failure must roll back the already-persisted form.
        assertThatThrownBy(() -> tx.execute(status -> {
            var saved = forms.save(FormSubmission.submit(rollbackCase, FormNumber.I, "{}", io.id(), Instant.now()));
            rolledBackId[0] = saved.id();
            events.publishEvent(new FormSubmittedEvent(Long.MAX_VALUE, rollbackCase, FormNumber.I));
            return saved;
        })).isInstanceOf(com.tribunaltrack.shared.exception.ResourceNotFoundException.class);
        assertThat(forms.findById(rolledBackId[0])).isEmpty();
        assertThat(copies.findByFormSubmissionId(rolledBackId[0])).isEmpty();

        assertThatThrownBy(() -> tx.execute(status -> {
            var saved = forms.save(FormSubmission.submit(rollbackCase, FormNumber.I, "{}", io.id(), Instant.now()));
            rolledBackId[0] = saved.id();
            routing.routeForSubmission(saved.id());
            assertThat(copies.findByFormSubmissionId(saved.id())).hasSize(3);
            throw new IllegalStateException("simulated failure after copy writes");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(forms.findById(rolledBackId[0])).isEmpty();
        assertThat(copies.findByFormSubmissionId(rolledBackId[0])).isEmpty();
    }

    @Test
    void migrationGrantsMatchTheStakeholderWorkflow() {
        for (String role : List.of("OWNER", "CLAIMANT", "IO")) {
            String permission = role.equals("IO") ? "STAKEHOLDER_VERIFY" : "FORM_COPY_READ";
            assertThat(jdbc.queryForObject("SELECT count(*) FROM role_permissions rp "
                    + "JOIN roles r ON r.id=rp.role_id JOIN permissions p ON p.id=rp.permission_id "
                    + "WHERE r.role_name=? AND p.code=?", Integer.class, role, permission)).isEqualTo(1);
        }
    }

    private long newCase() {
        authenticate(io);
        return cases.save(com.tribunaltrack.caseregistry.domain.model.Case.register(
                FirIdentifier.of(unique(), LocalDate.now(), "Hardening PS", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY)).id();
    }

    private Person verified(long caseId, String role) {
        var person = stakeholders.addStakeholder(caseId, role, details(unique()));
        return stakeholders.verifyPerson(caseId, person.id(), io.id());
    }

    private static CaseCommands.PersonDetails details(String name) {
        return new CaseCommands.PersonDetails(name, null, null, null, null, null);
    }

    private User account(String role) {
        return users.provision(unique(), "test-passphrase-123", "Test account", null, role);
    }

    private static String unique() { return "hard." + UUID.randomUUID().toString().substring(0, 12); }

    private void authenticate(User user) {
        TestPrincipals.authenticateAs(user.id(), user.username().value(), user.role().name().value());
    }

    private List<Boolean> race(Callable<?> first, Callable<?> second) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try {
            var futures = new ArrayList<Future<Boolean>>();
            for (var action : List.of(first, second)) {
                futures.add(pool.submit(() -> {
                    authenticate(io);
                    ready.countDown();
                    try {
                        if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("start timed out");
                        action.call();
                        return true;
                    } catch (ValidationException expectedConflict) {
                        return false;
                    } finally { TestPrincipals.clear(); }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));
        } finally { pool.shutdownNow(); }
    }
}
