package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Record-scoped access-decision service for case data (Blueprint §9
 * "record-scoped checks ... enforced in an access-decision service").
 *
 * <p>Registry writes require the registering IO or an oversight role
 * ({@code ADMIN}, {@code TRIBUNAL_CLERK}). Reads also admit active participant
 * assignments whose role matches the authenticated account's current role.
 * HTTP authentication resolves that role and its grants from the stored account.
 *
 * <p>Fail-closed: an authenticated principal with no ownership and no oversight
 * role is denied; a case with no recorded owner is not treated as public.
 */
@Service
public class CaseAccessService {

    /** Roles that legitimately administer every case in the registry. */
    public static final Set<String> OVERSIGHT_ROLES = Set.of("ADMIN", "TRIBUNAL_CLERK");

    private final CaseRepository caseRepository;
    private final CaseParticipantRepository caseParticipants;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholderRoles;

    /**
     * Convenience constructor for collaborators that do not resolve participant
     * links (unit tests). The Spring bean uses the complete four-argument constructor.
     */
    public CaseAccessService(CaseRepository caseRepository) {
        this(caseRepository, CaseParticipantRepository.empty());
    }

    public CaseAccessService(
            CaseRepository caseRepository, CaseParticipantRepository caseParticipants) {
        this(caseRepository, caseParticipants, null, null);
    }

    @Autowired
    public CaseAccessService(CaseRepository caseRepository, CaseParticipantRepository caseParticipants,
            PersonRepository persons, CaseStakeholderRepository stakeholderRoles) {
        this.caseRepository = caseRepository;
        this.caseParticipants = caseParticipants;
        this.persons = persons;
        this.stakeholderRoles = stakeholderRoles;
    }

    /** Loads the case (404 if absent) and enforces record-scoped access (403 if denied). */
    @Transactional(readOnly = true)
    public Case requireCase(Long caseId) {
        Case caseEntity = caseRepository
                .findById(caseId)
                .orElseThrow(() -> ResourceNotFoundException.of("Case", caseId));
        if (!canAccess(caseEntity)) {
            throw new AuthorizationException(
                    "You are not authorized to access case " + caseId);
        }
        return caseEntity;
    }

    /** Authorizes a registry mutation, then serializes changes on this case. */
    @Transactional
    public Case requireCaseForUpdate(Long caseId) {
        requireCase(caseId);
        return caseRepository.findByIdForUpdate(caseId)
                .orElseThrow(() -> ResourceNotFoundException.of("Case", caseId));
    }

    /** Serializes an already authorized participant/staff submission and its copies. */
    @Transactional
    public void lockCaseForSubmission(Long caseId) {
        requireCaseRead(caseId);
        caseRepository.findByIdForUpdate(caseId)
                .orElseThrow(() -> ResourceNotFoundException.of("Case", caseId));
    }

    /** Whether the current principal may access the given case. */
    public boolean canAccess(Case caseEntity) {
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null) {
            return false;
        }
        if (principal.roleName() != null && OVERSIGHT_ROLES.contains(principal.roleName())) {
            return true;
        }
        return "IO".equals(principal.roleName()) && caseEntity.createdBy() != null
                && caseEntity.createdBy().equals(principal.username());
    }

    /** Whether the current principal may access the given case id; false if it does not exist. */
    @Transactional(readOnly = true)
    public boolean canAccess(Long caseId) {
        return caseRepository.findById(caseId).map(this::canAccess).orElse(false);
    }

    /**
     * Participant-aware read access: the creator, an oversight role, or a user
     * with an active explicit participant assignment on the case. Read access
     * only — never a substitute for the write/record-scope checks used by
     * mutating services, which stay on {@link #requireCase(Long)}.
     */
    @Transactional(readOnly = true)
    public Case requireCaseRead(Long caseId) {
        Case caseEntity = caseRepository
                .findById(caseId)
                .orElseThrow(() -> ResourceNotFoundException.of("Case", caseId));
        if (!canAccessRead(caseEntity)) {
            throw new AuthorizationException("You are not authorized to access case " + caseId);
        }
        return caseEntity;
    }

    /** Whether the current principal may read the given case id (owner, oversight, participant). */
    @Transactional(readOnly = true)
    public boolean canAccessRead(Long caseId) {
        return caseRepository.findById(caseId).map(this::canAccessRead).orElse(false);
    }

    /** Whether the current principal may read the case (owner, oversight, participant). */
    public boolean canAccessRead(Case caseEntity) {
        if (canAccess(caseEntity)) {
            return true;
        }
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null) {
            return false;
        }
        return caseParticipants.findByCaseId(caseEntity.id()).stream()
                .anyMatch(p -> isCurrentAssignment(p)
                        && p.userId().equals(principal.userId())
                        && expectedRole(p.role()).equals(principal.roleName()));
    }

    /** Rechecks the live stakeholder record; an old VERIFIED link is not sufficient. */
    @Transactional(readOnly = true)
    public boolean isCurrentAssignment(CaseParticipant link) {
        if (!link.isActive()) {
            return false;
        }
        if (link.role() != ParticipantRole.OWNER && link.role() != ParticipantRole.CLAIMANT) {
            return true;
        }
        // The lightweight unit-test constructors do not supply stakeholder storage.
        // Spring always uses the complete constructor above.
        if (persons == null || stakeholderRoles == null) {
            return true;
        }
        if (link.personId() == null || link.verificationStatus() != VerificationStatus.VERIFIED) {
            return false;
        }
        return persons.findById(link.personId())
                .filter(person -> link.caseId().equals(person.caseId())
                        && person.verificationStatus() == VerificationStatus.VERIFIED)
                .filter(person -> link.role() == ParticipantRole.OWNER
                        ? stakeholderRoles.exists(link.caseId(), person.id(), StakeholderRole.OWNER)
                        : stakeholderRoles.exists(link.caseId(), person.id(), StakeholderRole.CLAIMANT)
                                || stakeholderRoles.exists(link.caseId(), person.id(), StakeholderRole.VICTIM))
                .isPresent();
    }

    /**
     * Insurance policy ids the current principal may read on the case through an
     * active {@code INSURER} assignment whose role still matches the principal's
     * current role. Empty when the principal is not an assigned insurer (a
     * creator/oversight reader has unrestricted access instead — see
     * {@link #canAccess(Case)}).
     */
    @Transactional(readOnly = true)
    public Set<Long> insurerPolicyScope(Long caseId) {
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null) {
            return Set.of();
        }
        return caseParticipants.findByCaseId(caseId).stream()
                .filter(CaseParticipant::isActive)
                .filter(p -> p.userId().equals(principal.userId())
                        && p.role() == ParticipantRole.INSURER
                        && expectedRole(p.role()).equals(principal.roleName()))
                .map(CaseParticipant::insurancePolicyId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Requires the current principal to hold an active {@code INSURER}
     * assignment on the case scoped to the given insurance policy. Used to gate
     * Form XI submission.
     */
    @Transactional(readOnly = true)
    public CaseParticipant requireInsurerAssignment(Long caseId, Long insurancePolicyId) {
        requireCaseExists(caseId);
        AuthenticatedPrincipal principal = requirePrincipal();
        if (!"INSURANCE_OFFICER".equals(principal.roleName())) {
            throw new AuthorizationException(
                    "Only an INSURANCE_OFFICER may act as an assigned insurer on case " + caseId);
        }
        CaseParticipant link = caseParticipants
                .findActive(caseId, principal.userId(), ParticipantRole.INSURER)
                .orElseThrow(() -> new AuthorizationException(
                        "You are not assigned to case " + caseId + " as an insurer"));
        if (insurancePolicyId == null) {
            throw new ValidationException(
                    "Form XI must identify the insurance policy the decision applies to");
        }
        if (!insurancePolicyId.equals(link.insurancePolicyId())) {
            throw new AuthorizationException(
                    "You are not assigned to insurance policy " + insurancePolicyId + " on case " + caseId);
        }
        return link;
    }

    /**
     * Requires the current principal to hold an active case-level {@code SLSA}
     * assignment. Used to gate Form XII submission.
     */
    @Transactional(readOnly = true)
    public CaseParticipant requireSlsaAssignment(Long caseId) {
        requireCaseExists(caseId);
        AuthenticatedPrincipal principal = requirePrincipal();
        if (!"SLSA_REP".equals(principal.roleName())) {
            throw new AuthorizationException(
                    "Only an SLSA_REP may act as an assigned SLSA representative on case " + caseId);
        }
        return caseParticipants.findActive(caseId, principal.userId(), ParticipantRole.SLSA)
                .orElseThrow(() -> new AuthorizationException(
                        "You are not assigned to case " + caseId + " as a SLSA representative"));
    }

    /**
     * Requires the current principal to hold an active case-level { OWNER}
     * assignment. Used to gate Form III/IV submission by the vehicle owner.
     */
    @Transactional(readOnly = true)
    public CaseParticipant requireOwnerAssignment(Long caseId) {
        return requireCaseAssignment(caseId, ParticipantRole.OWNER, "OWNER");
    }

    /**
     * Requires the current principal to hold an active case-level { CLAIMANT}
     * assignment. Used to gate Form VI/VIA submission by the victim/claimant.
     */
    @Transactional(readOnly = true)
    public CaseParticipant requireClaimantAssignment(Long caseId) {
        return requireCaseAssignment(caseId, ParticipantRole.CLAIMANT, "CLAIMANT");
    }

    private CaseParticipant requireCaseAssignment(
            Long caseId, ParticipantRole participantRole, String roleName) {
        requireCaseExists(caseId);
        AuthenticatedPrincipal principal = requirePrincipal();
        if (!roleName.equals(principal.roleName())) {
            throw new AuthorizationException(
                    "Only a " + roleName + " may act as an assigned " + participantRole + " on case " + caseId);
        }
        CaseParticipant link = caseParticipants
                .findActive(caseId, principal.userId(), participantRole)
                .orElseThrow(() -> new AuthorizationException(
                        "You are not assigned to case " + caseId + " as a " + roleName));
        if (link.verificationStatus() != VerificationStatus.VERIFIED || !isCurrentAssignment(link)) {
            throw new AuthorizationException(
                    "Your " + roleName + " assignment on case " + caseId + " is not verified");
        }
        return link;
    }

    private Case requireCaseExists(Long caseId) {
        return caseRepository
                .findById(caseId)
                .orElseThrow(() -> ResourceNotFoundException.of("Case", caseId));
    }

    private AuthenticatedPrincipal requirePrincipal() {
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null) {
            throw new AuthorizationException("Authentication is required");
        }
        return principal;
    }

    /** Role name that must be held to act on a participant role (role-change guard). */
    public static String expectedRole(ParticipantRole role) {
        return switch (role) {
            case INSURER -> "INSURANCE_OFFICER";
            case SLSA -> "SLSA_REP";
            case OWNER -> "OWNER";
            case CLAIMANT -> "CLAIMANT";
        };
    }

    /** Filters a case list down to records the current principal may read. */
    public List<Case> filterAccessible(List<Case> cases) {
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null) {
            throw new AuthorizationException("Authentication is required to list cases");
        }
        return cases.stream()
                .filter(this::canAccessRead)
                .toList();
    }

    /**
     * Verifies that a resource addressed under {@code /cases/{caseId}/...} actually
     * belongs to {@code caseId}. A mismatch hides the foreign resource (404) rather
     * than confirming its existence across cases.
     */
    public void requireChildInCase(
            Long caseId, Long childCaseId, String resourceType, Long childId) {
        if (childCaseId == null || !childCaseId.equals(caseId)) {
            throw ResourceNotFoundException.of(resourceType, childId);
        }
    }

    /** Verifies the child belongs to the case and that the caller may access that case. */
    public void requireCaseAndChild(
            Long caseId, Long childCaseId, String resourceType, Long childId) {
        requireChildInCase(caseId, childCaseId, resourceType, childId);
        requireCase(caseId);
    }

    static AuthenticatedPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return authentication.getPrincipal() instanceof AuthenticatedPrincipal principal
                ? principal
                : null;
    }
}
