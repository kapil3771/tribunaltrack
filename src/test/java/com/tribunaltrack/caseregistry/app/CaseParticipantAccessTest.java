package com.tribunaltrack.caseregistry.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantAssignedEvent;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Patch E0 — explicit case/policy participant assignment and participant-scoped
 * read access. Participant links grant read access and Form XI/XII submission
 * only; they never grant registry/investigation/compensation/workflow mutation
 * rights (which remain on {@code CaseAccessService.requireCase}).
 */
class CaseParticipantAccessTest {

    private static final long INSURER_USER = 10L;
    private static final long SLSA_USER = 20L;

    private InMemoryCaseRepository cases;
    private InMemoryCaseParticipantRepository participants;
    private CaseAccessService access;
    private InsurancePolicyRepository policies;
    private UserRepository users;
    private PersonRepository persons;
    private CaseStakeholderRepository stakeholders;
    private ApplicationEventPublisher events;
    private CaseParticipantService service;

    private Case caseA;
    private Case caseB;

    @BeforeEach
    void setUp() {
        cases = new InMemoryCaseRepository();
        participants = new InMemoryCaseParticipantRepository();
        access = new CaseAccessService(cases, participants);
        policies = mock(InsurancePolicyRepository.class);
        users = mock(UserRepository.class);
        persons = mock(PersonRepository.class);
        stakeholders = mock(CaseStakeholderRepository.class);
        events = mock(ApplicationEventPublisher.class);
        service = new CaseParticipantService(access, participants, persons,
                stakeholders, policies, users, events);

        TestPrincipals.authenticate("io", "IO");
        caseA = cases.save(register("A/2024", "PS-A"));
        TestPrincipals.authenticate("io", "IO");
        caseB = cases.save(register("B/2024", "PS-B"));

        when(users.findById(INSURER_USER)).thenReturn(Optional.of(user(INSURER_USER, "ins", "INSURANCE_OFFICER", true)));
        when(users.findById(SLSA_USER)).thenReturn(Optional.of(user(SLSA_USER, "slsa", "SLSA_REP", true)));
        when(policies.findById(5L)).thenReturn(Optional.of(policy(5L, caseA.id())));
        when(policies.findById(6L)).thenReturn(Optional.of(policy(6L, caseB.id())));
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Case register(String fir, String ps) {
        return Case.register(FirIdentifier.of(fir, LocalDate.now(), ps, null),
                LocalDate.now(), null, null, NatureOfAccident.INJURY);
    }

    private User user(Long id, String username, String role, boolean enabled) {
        return User.rehydrate(id, Username.of(username), HashedPassword.ofHash("$2a$dummy"),
                null, null, Role.rehydrate(id + 100, RoleName.of(role), role, Set.of()),
                enabled, false, null);
    }

    private InsurancePolicy policy(Long id, Long caseId) {
        return InsurancePolicy.rehydrate(id, caseId, null, "P-" + id, null, "Insurer", null);
    }

    // --- assignment management ---

    @Test
    void tribunalClerkAssignsInsurerToPolicyOfCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        CaseParticipant assigned = service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);

        assertNotNull(assigned.id());
        assertTrue(assigned.isActive());
        assertEquals(5L, assigned.insurancePolicyId());
        verify(events).publishEvent(any(CaseParticipantAssignedEvent.class));
    }

    @Test
    void insurerCannotAssignThemselvesOrOthers() {
        TestPrincipals.authenticateAs(INSURER_USER, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class,
                () -> service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, INSURER_USER));
        verify(events, never()).publishEvent(any(CaseParticipantAssignedEvent.class));
    }

    @Test
    void targetRoleMustMatchParticipantRole() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), SLSA_USER, ParticipantRole.INSURER, 5L, 99L));
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), INSURER_USER, ParticipantRole.SLSA, null, 99L));
    }

    @Test
    void policyMustBelongToSameCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 6L, 99L));
    }

    @Test
    void insurerNeedsPolicyAndSlsaMustNot() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, null, 99L));
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), SLSA_USER, ParticipantRole.SLSA, 5L, 99L));
        assertEquals(null, service.assign(caseA.id(), SLSA_USER, ParticipantRole.SLSA, null, 99L)
                .insurancePolicyId());
    }

    @Test
    void duplicateActiveAssignmentIsRejected() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L));
    }

    @Test
    void inactiveUserCannotBeAssigned() {
        when(users.findById(SLSA_USER)).thenReturn(Optional.of(user(SLSA_USER, "slsa", "SLSA_REP", false)));
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), SLSA_USER, ParticipantRole.SLSA, null, 99L));
    }

    @Test
    void unknownUserIsNotFound() {
        when(users.findById(999L)).thenReturn(Optional.empty());
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertThrows(ResourceNotFoundException.class,
                () -> service.assign(caseA.id(), 999L, ParticipantRole.SLSA, null, 99L));
    }

    @Test
    void revokeStampsAndSecondRevokeFails() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        CaseParticipant assigned = service.assign(caseA.id(), SLSA_USER, ParticipantRole.SLSA, null, 99L);

        CaseParticipant revoked = service.revoke(caseA.id(), assigned.id(), 99L);
        assertFalse(revoked.isActive());
        assertNotNull(revoked.revokedAt());
        assertThrows(ValidationException.class, () -> service.revoke(caseA.id(), assigned.id(), 99L));
    }

    @Test
    void revokeOfForeignCaseParticipantIsNotFound() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        CaseParticipant inB = service.assign(caseB.id(), SLSA_USER, ParticipantRole.SLSA, null, 99L);
        assertThrows(ResourceNotFoundException.class, () -> service.revoke(caseA.id(), inB.id(), 99L));
    }

    // --- participant-scoped access ---

    @Test
    void assignedInsurerReadsCaseAndAuthorizesItsPolicy() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);

        TestPrincipals.authenticateAs(INSURER_USER, "ins", "INSURANCE_OFFICER");
        assertEquals(caseA.id(), access.requireCaseRead(caseA.id()).id());
        assertEquals(5L, access.requireInsurerAssignment(caseA.id(), 5L).insurancePolicyId());
    }

    @Test
    void changedRoleLosesCaseListDetailAndPolicyAccess() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);
        TestPrincipals.authenticateAs(INSURER_USER, "ins", "CLAIMANT");
        assertTrue(access.filterAccessible(cases.findAll()).isEmpty());
        assertFalse(access.canAccessRead(caseA));
        assertTrue(access.insurerPolicyScope(caseA.id()).isEmpty());
        assertThrows(AuthorizationException.class, () -> access.requireInsurerAssignment(caseA.id(), 5L));
    }

    @Test
    void assignedSlsaRepReadsCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), SLSA_USER, ParticipantRole.SLSA, null, 99L);

        TestPrincipals.authenticateAs(SLSA_USER, "slsa", "SLSA_REP");
        assertEquals(caseA.id(), access.requireCaseRead(caseA.id()).id());
        assertNotNull(access.requireSlsaAssignment(caseA.id()));
    }

    @Test
    void participantCannotAccessUnlinkedCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);

        TestPrincipals.authenticateAs(INSURER_USER, "ins", "INSURANCE_OFFICER");
        assertThrows(AuthorizationException.class, () -> access.requireCaseRead(caseB.id()));
        assertThrows(AuthorizationException.class, () -> access.requireInsurerAssignment(caseB.id(), 6L));
    }

    @Test
    void participantAccessDoesNotGrantWriteRecordScope() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);

        TestPrincipals.authenticateAs(INSURER_USER, "ins", "INSURANCE_OFFICER");
        // requireCase is the mutation/record-scope guard and must stay deny-by-default.
        assertThrows(AuthorizationException.class, () -> access.requireCase(caseA.id()));
    }

    @Test
    void revokedAssignmentIsRejectedOnSubsequentChecks() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        CaseParticipant assigned = service.assign(caseA.id(), SLSA_USER, ParticipantRole.SLSA, null, 99L);
        service.revoke(caseA.id(), assigned.id(), 99L);

        TestPrincipals.authenticateAs(SLSA_USER, "slsa", "SLSA_REP");
        assertThrows(AuthorizationException.class, () -> access.requireCaseRead(caseA.id()));
        assertThrows(AuthorizationException.class, () -> access.requireSlsaAssignment(caseA.id()));
    }

    @Test
    void participantWhoseCurrentRoleNoLongerMatchesIsDenied() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        service.assign(caseA.id(), INSURER_USER, ParticipantRole.INSURER, 5L, 99L);

        // Same user id/username but the principal's current role no longer matches
        // the assigned participant role (role-change guard).
        TestPrincipals.authenticateAs(INSURER_USER, "ins", "IO");
        assertThrows(AuthorizationException.class, () -> access.requireCaseRead(caseA.id()));
        assertThrows(AuthorizationException.class, () -> access.requireInsurerAssignment(caseA.id(), 5L));
        assertTrue(access.insurerPolicyScope(caseA.id()).isEmpty());
    }

    // --- stakeholder (OWNER / CLAIMANT) assignments ---

    private static final long OWNER_USER = 30L;
    private static final long CLAIMANT_USER = 40L;
    private static final long OWNER_PERSON = 301L;
    private static final long CLAIMANT_PERSON = 401L;

    @Test
    void ownerAssignmentRequiresOwnerRoleAndCarriesNoPolicy() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        when(users.findById(OWNER_USER)).thenReturn(Optional.of(user(OWNER_USER, "owner", "OWNER", true)));

        // A policy must not be attached to an OWNER assignment.
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER, 5L, 99L));
        verifiedStakeholder(OWNER_PERSON, caseA.id(), StakeholderRole.OWNER);
        assertNull(service.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER, null, OWNER_PERSON,
                99L).insurancePolicyId());

        // The target account's role must match the participant role.
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), INSURER_USER, ParticipantRole.OWNER, null, 99L));
    }

    @Test
    void claimantAssignmentRequiresClaimantRoleAndGrantsReadOnly() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        when(users.findById(CLAIMANT_USER))
                .thenReturn(Optional.of(user(CLAIMANT_USER, "claimant", "CLAIMANT", true)));
        verifiedStakeholder(CLAIMANT_PERSON, caseA.id(), StakeholderRole.CLAIMANT);
        var link = service.assign(caseA.id(), CLAIMANT_USER, ParticipantRole.CLAIMANT, null,
                CLAIMANT_PERSON, 99L);
        assertEquals(VerificationStatus.VERIFIED, link.verificationStatus());

        TestPrincipals.authenticateAs(CLAIMANT_USER, "claimant", "CLAIMANT");
        assertEquals(caseA.id(), access.requireCaseRead(caseA.id()).id());
        assertNotNull(access.requireClaimantAssignment(caseA.id()));
        // Read-only: record-scope mutation and foreign cases stay denied.
        assertThrows(AuthorizationException.class, () -> access.requireCase(caseA.id()));
        assertThrows(AuthorizationException.class, () -> access.requireCaseRead(caseB.id()));
    }

    @Test
    void ownerAssignmentGrantsReadToOwnCaseOnly() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        when(users.findById(OWNER_USER)).thenReturn(Optional.of(user(OWNER_USER, "owner", "OWNER", true)));
        verifiedStakeholder(OWNER_PERSON, caseA.id(), StakeholderRole.OWNER);
        service.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER, null, OWNER_PERSON, 99L);

        TestPrincipals.authenticateAs(OWNER_USER, "owner", "OWNER");
        assertEquals(caseA.id(), access.requireOwnerAssignment(caseA.id()).caseId());
        assertThrows(AuthorizationException.class, () -> access.requireOwnerAssignment(caseB.id()));
        assertThrows(AuthorizationException.class, () -> access.requireCaseRead(caseB.id()));
    }

    @Test
    void ownerAssignmentRequiresAVerifiedStakeholderRecord() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        when(users.findById(OWNER_USER)).thenReturn(Optional.of(user(OWNER_USER, "owner", "OWNER", true)));

        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER, null, 99L));

        when(persons.findById(OWNER_PERSON)).thenReturn(Optional.of(person(
                OWNER_PERSON, caseA.id(), VerificationStatus.UNVERIFIED)));
        when(stakeholders.exists(caseA.id(), OWNER_PERSON, StakeholderRole.OWNER)).thenReturn(true);
        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER, null,
                        OWNER_PERSON, 99L));
    }

    @Test
    void ownerAssignmentRejectsAStakeholderRecordFromAnotherCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        when(users.findById(OWNER_USER)).thenReturn(Optional.of(user(OWNER_USER, "owner", "OWNER", true)));
        when(persons.findById(OWNER_PERSON)).thenReturn(Optional.of(person(
                OWNER_PERSON, caseB.id(), VerificationStatus.VERIFIED)));

        assertThrows(ValidationException.class,
                () -> service.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER, null,
                        OWNER_PERSON, 99L));
    }

    @Test
    void unverifiedOwnerLinkDoesNotAuthorizeStakeholderForms() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        participants.save(CaseParticipant.assign(caseA.id(), OWNER_USER, ParticipantRole.OWNER,
                null, OWNER_PERSON, VerificationStatus.UNVERIFIED, 99L, Instant.now()));

        TestPrincipals.authenticateAs(OWNER_USER, "owner", "OWNER");
        assertThrows(AuthorizationException.class, () -> access.requireOwnerAssignment(caseA.id()));
    }

    private void verifiedStakeholder(long personId, long caseId, StakeholderRole role) {
        when(persons.findById(personId)).thenReturn(Optional.of(person(
                personId, caseId, VerificationStatus.VERIFIED)));
        when(stakeholders.exists(caseId, personId, role)).thenReturn(true);
    }

    private static Person person(long id, long caseId, VerificationStatus status) {
        return Person.rehydrate(id, caseId, PersonName.of("Stakeholder " + id), null, null, null, null,
                status, status == VerificationStatus.VERIFIED ? Instant.now() : null,
                status == VerificationStatus.VERIFIED ? 99L : null);
    }
}
