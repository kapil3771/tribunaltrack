package com.tribunaltrack.notification.api;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.PermissionRepository;
import com.tribunaltrack.identity.domain.repository.RoleRepository;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.notification.app.NotificationQueryService;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.support.PostgresIntegrationTest;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** HTTP security and durable notification reads on disposable PostgreSQL only. */
@AutoConfigureMockMvc
class NotificationAccessIT extends PostgresIntegrationTest {

    @Autowired private MockMvc http;
    @Autowired private AccessTokenService tokens;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private PermissionRepository permissions;
    @Autowired private CaseRepository cases;
    @Autowired private CaseParticipantRepository participants;
    @Autowired private PersonRepository persons;
    @Autowired private CaseStakeholderRepository stakeholders;
    @Autowired private NotificationEventRepository notifications;
    @Autowired private NotificationQueryService queries;
    @Autowired private PlatformTransactionManager transactions;

    private User recipient;
    private String token;
    private Case caseOne;
    private Case caseTwo;
    private NotificationEvent eventOne;
    private NotificationEvent eventTwo;
    private CaseParticipant assignment;

    @BeforeEach
    void setUp() {
        TestPrincipals.authenticate("a1.io", "IO");
        caseOne = newCase();
        caseTwo = newCase();
        TestPrincipals.clear();
        recipient = newUser(roles.findByName(RoleName.of("SLSA_REP")).orElseThrow());
        assignment = participants.save(CaseParticipant.assign(caseOne.id(), recipient.id(),
                ParticipantRole.SLSA, null, recipient.id(), Instant.now()));
        eventOne = newNotification(caseOne);
        eventTwo = newNotification(caseTwo);
        token = tokens.issue(recipient).value();
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void authorizedFeedListsOnlyAssignedCaseAndForeignCaseAndEventAreDenied() throws Exception {
        assertReadable();
        http.perform(get("/api/v1/notifications/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].caseId").value(caseOne.id()));
        http.perform(get("/api/v1/cases/" + caseTwo.id() + "/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        http.perform(get("/api/v1/notifications/" + eventTwo.id())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void assignmentRevocationRemovesFeedEntriesAndDeniesCaseAndIndividualReads() throws Exception {
        assertReadable();
        assignment.revoke(Instant.now());
        participants.save(assignment);
        assertCaseAccessRevoked();
    }

    @Test
    void currentRoleMismatchRemovesAnOtherwiseActiveAssignmentFromTheFeed() throws Exception {
        assertReadable();
        recipient.assignRole(roles.findByName(RoleName.of("INSURANCE_OFFICER")).orElseThrow());
        users.save(recipient);
        assertCaseAccessRevoked();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void disabledOrPermanentlyLockedAccountCannotReadAnyProtectedFeed(boolean lock) throws Exception {
        assertReadable();
        if (lock) recipient.lock(); else recipient.disable();
        users.save(recipient);
        for (String path : paths()) {
            http.perform(get(path).header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void previouslyIssuedTokenCannotRetainRemovedNotificationPermission() throws Exception {
        // A private test role avoids changing any shared seeded role's grants.
        Role isolated = new TransactionTemplate(transactions).execute(transaction -> {
            Role role = Role.create(RoleName.of("A1_" + UUID.randomUUID().toString().replace("-", "")),
                    "Isolated notification grant regression");
            role.grant(permissions.findByCode(PermissionCode.of("NOTIFICATION_READ")).orElseThrow());
            return roles.save(role);
        });
        recipient.assignRole(isolated);
        users.save(recipient);
        token = tokens.issue(recipient).value();
        http.perform(get("/api/v1/notifications/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        isolated.revoke(PermissionCode.of("NOTIFICATION_READ"));
        roles.save(isolated);
        for (String path : paths()) {
            http.perform(get(path).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void ownerFeedRechecksLiveVerificationAndStakeholderRole(boolean removeRole) throws Exception {
        recipient = newUser(roles.findByName(RoleName.of("OWNER")).orElseThrow());
        Person person = persons.save(Person.record(caseOne.id(), PersonName.of("A1 Test Owner"),
                null, null, null, null));
        person.verify(recipient.id(), Instant.now());
        persons.save(person);
        stakeholders.save(CaseStakeholder.of(caseOne.id(), person.id(), StakeholderRole.OWNER));
        participants.save(CaseParticipant.assign(caseOne.id(), recipient.id(), ParticipantRole.OWNER,
                null, person.id(), VerificationStatus.VERIFIED, recipient.id(), Instant.now()));
        token = tokens.issue(recipient).value();
        assertReadable();
        if (removeRole) {
            stakeholders.delete(caseOne.id(), person.id(), StakeholderRole.OWNER);
        } else {
            person.updateDetails(PersonName.of("A1 Changed Owner"), null, null, null, null);
            persons.save(person);
        }
        assertCaseAccessRevoked();
    }

    @Test
    void serviceRejectsForeignOrUnauthenticatedPersonalFeedIdentity() {
        TestPrincipals.authenticateAs(recipient.id(), recipient.username().value(), "SLSA_REP",
                "NOTIFICATION_READ");
        assertThatThrownBy(() -> queries.listForUser(recipient.id() + 100000))
                .isInstanceOf(AuthorizationException.class);
        TestPrincipals.clear();
        assertThatThrownBy(() -> queries.listForUser(recipient.id()))
                .isInstanceOf(AuthorizationException.class);
    }

    private void assertReadable() throws Exception {
        for (String path : paths()) {
            http.perform(get(path).header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
        }
    }

    private void assertCaseAccessRevoked() throws Exception {
        http.perform(get("/api/v1/notifications/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        http.perform(get("/api/v1/cases/" + caseOne.id() + "/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        http.perform(get("/api/v1/notifications/" + eventOne.id())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    private String[] paths() {
        return new String[] {"/api/v1/notifications/me",
                "/api/v1/cases/" + caseOne.id() + "/notifications",
                "/api/v1/notifications/" + eventOne.id()};
    }

    private Case newCase() {
        return cases.save(Case.register(FirIdentifier.of("A1/" + UUID.randomUUID(), LocalDate.now(),
                "A1 Test PS", null), LocalDate.now(), null, null, NatureOfAccident.INJURY));
    }

    private User newUser(Role role) {
        return users.save(User.provision(Username.of("a1." + UUID.randomUUID()),
                HashedPassword.ofHash("$2a$synthetic-test-fixture"), "A1 test", null, role));
    }

    private NotificationEvent newNotification(Case caseEntity) {
        return notifications.save(NotificationEvent.pending(NotificationType.FORM_SUBMITTED,
                NotificationTopic.caseTopic(caseEntity.id()), caseEntity.id(), UUID.randomUUID(),
                Instant.now()).markDispatched());
    }
}
