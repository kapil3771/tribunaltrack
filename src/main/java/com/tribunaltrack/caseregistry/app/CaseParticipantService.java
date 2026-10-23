package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.domain.event.CaseParticipantAssignedEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantRevokedEvent;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import java.time.Instant;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Explicit case-participant assignment (Patch E0 access-control policy — not a
 * legal mandate). Only a caller already authorized for {@code PARTICIPANT_ASSIGN}
 * (case-scoped IO, Tribunal Clerk or Admin, enforced at the controller) reaches this service; it
 * additionally enforces record scope on the case and every structural rule:
 * target-user existence/active status, target-role↔participant-role match,
 * policy-belongs-to-case, and no duplicate active assignment.
 */
@Service
public class CaseParticipantService {

    private static final String INSURER_ROLE = "INSURANCE_OFFICER";
    private static final String SLSA_ROLE = "SLSA_REP";
    private static final String OWNER_ROLE = "OWNER";
    private static final String CLAIMANT_ROLE = "CLAIMANT";

    private final CaseAccessService caseAccess;
    private final CaseParticipantRepository participants;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholders;
    private final InsurancePolicyRepository policies;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public CaseParticipantService(
            CaseAccessService caseAccess,
            CaseParticipantRepository participants,
            PersonRepository persons,
            CaseStakeholderRepository stakeholders,
            InsurancePolicyRepository policies,
            UserRepository users,
            ApplicationEventPublisher events) {
        this.caseAccess = caseAccess;
        this.participants = participants;
        this.persons = persons;
        this.stakeholders = stakeholders;
        this.policies = policies;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public CaseParticipant assign(
            Long caseId, Long userId, ParticipantRole role, Long insurancePolicyId, Long actorUserId) {
        return assign(caseId, userId, role, insurancePolicyId, null, actorUserId);
    }

    /**
     * Assigns a participant, optionally binding it to a pre-registered stakeholder
     * record. When {@code personId} is supplied, the person must belong to the case
     * and hold the matching stakeholder role; the association is then marked VERIFIED.
     */
    @Transactional
    public CaseParticipant assign(
            Long caseId, Long userId, ParticipantRole role, Long insurancePolicyId, Long personId,
            Long actorUserId) {
        caseAccess.requireCaseForUpdate(caseId);
        CaseParticipant.requireOwnerSlotAvailable(participants.findByCaseId(caseId), role);
        User target = users.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
        if (!target.canAuthenticate()) {
            throw new ValidationException("User " + userId + " is not active and cannot be assigned");
        }
        requireRoleMatches(role, target);
        Long resolvedPolicyId = requirePolicyForRole(caseId, role, insurancePolicyId);
        Long resolvedPersonId = requireStakeholderRecord(caseId, role, personId);
        if (resolvedPersonId != null && participants.findByCaseId(caseId).stream()
                .anyMatch(link -> link.isActive() && link.role() == role
                        && resolvedPersonId.equals(link.personId()))) {
            throw new ValidationException("This stakeholder record is already assigned to an active "
                    + "account on this case. Review the existing assignment before creating another.");
        }
        if (participants.findActive(caseId, userId, role).isPresent()) {
            throw new ValidationException(
                    "User " + userId + " already has an active " + role + " assignment on case " + caseId);
        }
        CaseParticipant saved = participants.save(
                CaseParticipant.assign(caseId, userId, role, resolvedPolicyId, resolvedPersonId,
                        verificationFor(role, resolvedPersonId), actorUserId, Instant.now()));
        events.publishEvent(new CaseParticipantAssignedEvent(
                saved.id(), caseId, userId, role, resolvedPolicyId, actorUserId));
        return saved;
    }

    private Long requireStakeholderRecord(Long caseId, ParticipantRole role, Long personId) {
        boolean stakeholderRole = role == ParticipantRole.OWNER || role == ParticipantRole.CLAIMANT;
        if (stakeholderRole && personId == null) {
            throw new ValidationException(
                    "An " + role + " assignment must reference the verified stakeholder record it realizes");
        }
        if (role == ParticipantRole.OWNER) {
            CaseStakeholder.requireUnambiguousOwner(stakeholders.findByCaseId(caseId));
        }
        if (personId == null) {
            return null;
        }
        var person = persons.findById(personId)
                .orElseThrow(() -> ResourceNotFoundException.of("Person", personId));
        if (!caseId.equals(person.caseId())) {
            throw new ValidationException(
                    "Stakeholder record " + personId + " does not belong to case " + caseId);
        }
        StakeholderRole required = switch (role) {
            case OWNER -> StakeholderRole.OWNER;
            case CLAIMANT -> StakeholderRole.CLAIMANT;
            default -> throw new ValidationException(
                    "A stakeholder record may only be bound to an OWNER or CLAIMANT assignment");
        };
        boolean holdsRole = required == StakeholderRole.CLAIMANT
                ? stakeholders.exists(caseId, personId, StakeholderRole.CLAIMANT)
                        || stakeholders.exists(caseId, personId, StakeholderRole.VICTIM)
                : stakeholders.exists(caseId, personId, required);
        if (!holdsRole) {
            throw new ValidationException(
                    "Person " + personId + " does not hold the " + role + " stakeholder role on case " + caseId);
        }
        if (person.verificationStatus() != VerificationStatus.VERIFIED) {
            throw new ValidationException(
                    "Person " + personId + " is not verified; verify the stakeholder record before assignment");
        }
        return personId;
    }

    private static VerificationStatus verificationFor(
            ParticipantRole role, Long personId) {
        return (role == ParticipantRole.OWNER || role == ParticipantRole.CLAIMANT) && personId != null
                ? VerificationStatus.VERIFIED
                : VerificationStatus.UNVERIFIED;
    }

    @Transactional
    public CaseParticipant revoke(Long caseId, Long participantId, Long actorUserId) {
        caseAccess.requireCaseForUpdate(caseId);
        CaseParticipant participant = participants.findById(participantId)
                .orElseThrow(() -> ResourceNotFoundException.of("CaseParticipant", participantId));
        caseAccess.requireChildInCase(caseId, participant.caseId(), "CaseParticipant", participantId);
        participant.revoke(Instant.now());
        CaseParticipant saved = participants.save(participant);
        events.publishEvent(new CaseParticipantRevokedEvent(
                saved.id(), caseId, participant.userId(), participant.role(), actorUserId));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<CaseParticipant> list(Long caseId) {
        var caseEntity = caseAccess.requireCaseRead(caseId);
        var links = participants.findByCaseId(caseId);
        if (caseAccess.canAccess(caseEntity)) {
            return links;
        }
        AuthenticatedPrincipal principal = CaseAccessService.currentPrincipal();
        return links.stream().filter(link -> link.userId().equals(principal.userId())).toList();
    }

    /** Minimal account choices for case-scoped staff assignment; never a public user lookup. */
    public record AssignableAccount(Long userId, String username, String displayName, String role) {}

    @Transactional(readOnly = true)
    public List<AssignableAccount> assignableAccounts(Long caseId) {
        caseAccess.requireCase(caseId);
        return users.findAll().stream()
                .filter(User::canAuthenticate)
                .filter(user -> java.util.Set.of(INSURER_ROLE, SLSA_ROLE, OWNER_ROLE, CLAIMANT_ROLE)
                        .contains(user.role().name().value()))
                .map(user -> new AssignableAccount(user.id(), user.username().value(),
                        user.displayName(), user.role().name().value()))
                .toList();
    }

    private void requireRoleMatches(ParticipantRole role, User target) {
        String expected = switch (role) {
            case INSURER -> INSURER_ROLE;
            case SLSA -> SLSA_ROLE;
            case OWNER -> OWNER_ROLE;
            case CLAIMANT -> CLAIMANT_ROLE;
        };
        if (!expected.equals(target.role().name().value())) {
            throw new ValidationException(
                    "A " + role + " assignment requires a user with role " + expected
                            + ", but user " + target.id() + " has role " + target.role().name());
        }
    }

    private Long requirePolicyForRole(Long caseId, ParticipantRole role, Long insurancePolicyId) {
        if (role != ParticipantRole.INSURER) {
            if (insurancePolicyId != null) {
                throw new ValidationException(
                        "An " + role + " assignment must not reference an insurance policy");
            }
            return null;
        }
        if (insurancePolicyId == null) {
            throw new ValidationException("An INSURER assignment requires the insurance policy it applies to");
        }
        InsurancePolicy policy = policies.findById(insurancePolicyId)
                .orElseThrow(() -> ResourceNotFoundException.of("InsurancePolicy", insurancePolicyId));
        if (!policy.caseId().equals(caseId)) {
            throw new ValidationException(
                    "Insurance policy " + insurancePolicyId + " does not belong to case " + caseId);
        }
        return insurancePolicyId;
    }
}
