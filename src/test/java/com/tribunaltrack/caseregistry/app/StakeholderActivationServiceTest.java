package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseStakeholderRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryPersonRepository;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.model.StakeholderActivation;
import com.tribunaltrack.caseregistry.domain.repository.StakeholderActivationRepository;
import com.tribunaltrack.caseregistry.domain.vo.ActivationStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.identity.app.LoginRateLimiter;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.app.PasswordPolicy;
import com.tribunaltrack.identity.infra.security.IdentitySecurityProperties;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Staff-verified stakeholder activation: role derivation, single use, expiry and attempt limits. */
class StakeholderActivationServiceTest {

    private static final String CODE = "activation-code-value";

    private InMemoryCaseRepository cases;
    private InMemoryPersonRepository persons;
    private InMemoryCaseStakeholderRepository stakeholders;
    private InMemoryCaseParticipantRepository participants;
    private InMemoryActivationRepository activations;
    private UserRepository users;
    private UserAdminService userAdminService;
    private StakeholderActivationService service;

    private Long caseId;
    private Long personId;
    private final AtomicLong userIds = new AtomicLong(70);

    @BeforeEach
    void setUp() {
        cases = new InMemoryCaseRepository();
        persons = new InMemoryPersonRepository();
        stakeholders = new InMemoryCaseStakeholderRepository();
        participants = new InMemoryCaseParticipantRepository();
        activations = new InMemoryActivationRepository();
        users = mock(UserRepository.class);
        userAdminService = mock(UserAdminService.class);
        service = new StakeholderActivationService(
                new CaseAccessService(cases, participants), persons, stakeholders, participants,
                activations, users, userAdminService, mock(LoginRateLimiter.class), mock(AuditService.class),
                new PasswordPolicy(new IdentitySecurityProperties(null, null, null)), cases);

        TestPrincipals.authenticateAs(1L, "io1", "IO");
        caseId = cases.save(Case.register(
                FirIdentifier.of("ACT/1", LocalDate.now(), "PS", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY)).id();
        Person owner = persons.save(Person.record(caseId, PersonName.of("Owner One"),
                null, null, null, null));
        owner.verify(1L, Instant.now());
        personId = persons.save(owner).id();
        stakeholders.save(CaseStakeholder.of(caseId, personId, StakeholderRole.OWNER));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    @Test
    void issuedCodeCarriesDerivedRoleAndStoresOnlyTheHash() {
        var issued = service.initiate(caseId, personId, "owner.one", 1L);

        assertEquals("OWNER", issued.participantRole());
        assertEquals("owner.one", issued.username());
        assertFalse(CODE.equals(issued.code()));

        var stored = activations.findByTokenHash(StakeholderActivationService.sha256(issued.code()))
                .orElseThrow();
        assertEquals(ActivationStatus.PENDING, stored.status());
        assertNotEquals(issued.code(), stored.tokenHash());
        assertEquals(64, stored.tokenHash().length());
    }

    @Test
    void activationProvisionsTheAccountAndCreatesAVerifiedParticipantLink() {
        var issued = service.initiate(caseId, personId, "owner.one", 1L);
        long newUserId = userIds.incrementAndGet();
        when(users.existsByUsername(Username.of("owner.one"))).thenReturn(false);
        when(userAdminService.provision(anyString(), anyString(), any(), any(), anyString()))
                .thenReturn(user(newUserId, "owner.one", "OWNER"));

        var activated = service.activate(issued.code(), "Owner-pass-123!");

        assertEquals(newUserId, activated.userId());
        var link = participants.findActive(caseId, newUserId, ParticipantRole.OWNER).orElseThrow();
        assertEquals(personId, link.personId());
        assertEquals(VerificationStatus.VERIFIED, link.verificationStatus());
        assertEquals(ActivationStatus.CONSUMED,
                activations.findByTokenHash(StakeholderActivationService.sha256(issued.code()))
                        .orElseThrow().status());
    }

    @Test
    void anActivationCodeCannotBeUsedTwice() {
        var issued = service.initiate(caseId, personId, "owner.one", 1L);
        long newUserId = userIds.incrementAndGet();
        when(userAdminService.provision(anyString(), anyString(), any(), any(), anyString()))
                .thenReturn(user(newUserId, "owner.one", "OWNER"));

        service.activate(issued.code(), "Owner-pass-123!");

        assertThrows(ValidationException.class,
                () -> service.activate(issued.code(), "Owner-pass-123!"));
    }

    @Test
    void expiredCodeIsMarkedExpiredAndRejected() {
        String hash = StakeholderActivationService.sha256(CODE);
        activations.save(StakeholderActivation.issue(caseId, personId, ParticipantRole.OWNER,
                "owner.one", hash, Instant.now().minusSeconds(1), 5, 1L));

        assertThrows(ValidationException.class, () -> service.activate(CODE, "Owner-pass-123!"));
        assertEquals(ActivationStatus.EXPIRED, activations.findByTokenHash(hash).orElseThrow().status());
    }

    @Test
    void repeatedPasswordFailuresRevokeTheCode() {
        var issued = service.initiate(caseId, personId, "owner.one", 1L);

        for (int i = 0; i < 5; i++) {
            assertThrows(ValidationException.class,
                    () -> service.activate(issued.code(), "weak"));
        }
        var stored = activations.findByTokenHash(StakeholderActivationService.sha256(issued.code()))
                .orElseThrow();
        assertEquals(ActivationStatus.REVOKED, stored.status());
        assertEquals(5, stored.attempts());
    }

    @Test
    void personWithoutAStakeholderRoleCannotReceiveAnActivation() {
        Long stranger = persons.save(Person.record(caseId, PersonName.of("Stranger"),
                null, null, null, null)).id();

        assertThrows(ValidationException.class,
                () -> service.initiate(caseId, stranger, "stranger", 1L));
    }

    @Test
    void unverifiedStakeholderCannotReceiveAnActivation() {
        Long unverified = persons.save(Person.record(caseId, PersonName.of("Unverified Owner"),
                null, null, null, null)).id();
        stakeholders.save(CaseStakeholder.of(caseId, unverified, StakeholderRole.OWNER));

        assertThrows(ValidationException.class,
                () -> service.initiate(caseId, unverified, "owner.unverified", 1L));
    }

    @Test
    void issuingRequiresRecordScopeOnTheCase() {
        TestPrincipals.authenticateAs(2L, "io2", "IO");
        Long otherCase = cases.save(Case.register(
                FirIdentifier.of("ACT/2", LocalDate.now(), "PS", null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY)).id();
        Long otherPerson = persons.save(Person.record(otherCase, PersonName.of("Owner Two"),
                null, null, null, null)).id();
        stakeholders.save(CaseStakeholder.of(otherCase, otherPerson, StakeholderRole.OWNER));
        TestPrincipals.authenticateAs(1L, "io1", "IO");

        assertThrows(com.tribunaltrack.shared.exception.AuthorizationException.class,
                () -> service.initiate(otherCase, otherPerson, "owner.two", 1L));
        verify(userAdminService, org.mockito.Mockito.never())
                .provision(anyString(), anyString(), any(), any(), anyString());
    }

    private static User user(long id, String username, String role) {
        return User.rehydrate(id, Username.of(username), HashedPassword.ofHash("hash"),
                username, null, Role.create(RoleName.of(role), null), true, false, null);
    }

    /** Minimal in-memory activation store. */
    private static final class InMemoryActivationRepository implements StakeholderActivationRepository {
        private final Map<Long, StakeholderActivation> store = new LinkedHashMap<>();
        private final AtomicLong sequence = new AtomicLong();

        @Override
        public StakeholderActivation save(StakeholderActivation activation) {
            Long id = activation.id() == null ? sequence.incrementAndGet() : activation.id();
            StakeholderActivation persisted = StakeholderActivation.rehydrate(id,
                    activation.caseId(), activation.personId(), activation.participantRole(),
                    activation.username(), activation.tokenHash(), activation.status(),
                    activation.attempts(), activation.maxAttempts(), activation.expiresAt(),
                    activation.consumedAt(), activation.consumedUserId(), activation.createdBy());
            store.put(id, persisted);
            return persisted;
        }

        @Override
        public Optional<StakeholderActivation> findByTokenHash(String tokenHash) {
            return store.values().stream()
                    .filter(a -> a.tokenHash().equals(tokenHash))
                    .findFirst();
        }

        @Override
        public List<StakeholderActivation> findByCaseId(Long caseId) {
            return store.values().stream().filter(a -> a.caseId().equals(caseId)).toList();
        }

        @Override
        public boolean existsPending(Long caseId, Long personId, String participantRole) {
            return store.values().stream().anyMatch(a -> a.isPending()
                    && a.caseId().equals(caseId)
                    && a.personId().equals(personId)
                    && a.participantRole().name().equals(participantRole));
        }
    }
}
