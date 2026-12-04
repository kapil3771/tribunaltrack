package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.audit.app.AuditRecordRequest;
import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.model.StakeholderActivation;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.StakeholderActivationRepository;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.identity.app.LoginRateLimiter;
import com.tribunaltrack.identity.app.PasswordPolicy;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Staff-verified stakeholder activation. No email/SMS delivery channel exists, so
 * an authorised staff member verifies identity in person against the
 * pre-registered stakeholder record and issues a single-use, expiring code. The
 * stakeholder exchanges that code for credentials.
 *
 * <p>Only the SHA-256 hash of the code is stored. Codes are single-use, expire
 * after {@value #CODE_TTL_HOURS} hours and are revoked after a small number of
 * failed attempts. The issued role is derived from the pre-registered stakeholder
 * record — never chosen by the activating party.
 */
@Service
public class StakeholderActivationService {

    static final int CODE_TTL_HOURS = 72;
    private static final int MAX_ATTEMPTS = 5;

    private final CaseAccessService caseAccess;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholders;
    private final CaseParticipantRepository participants;
    private final StakeholderActivationRepository activations;
    private final UserRepository users;
    private final UserAdminService userAdminService;
    private final LoginRateLimiter rateLimiter;
    private final AuditService audit;
    private final PasswordPolicy passwordPolicy;
    private final CaseRepository cases;
    private final SecureRandom random = new SecureRandom();

    public StakeholderActivationService(
            CaseAccessService caseAccess,
            PersonRepository persons,
            CaseStakeholderRepository stakeholders,
            CaseParticipantRepository participants,
            StakeholderActivationRepository activations,
            UserRepository users,
            UserAdminService userAdminService,
            LoginRateLimiter rateLimiter,
            AuditService audit,
            PasswordPolicy passwordPolicy,
            CaseRepository cases) {
        this.caseAccess = caseAccess;
        this.persons = persons;
        this.stakeholders = stakeholders;
        this.participants = participants;
        this.activations = activations;
        this.users = users;
        this.userAdminService = userAdminService;
        this.rateLimiter = rateLimiter;
        this.audit = audit;
        this.passwordPolicy = passwordPolicy;
        this.cases = cases;
    }

    public record Issued(Long activationId, String code, String username, String participantRole,
            Long caseId, Long personId, Instant expiresAt) {
    }

    public record Activated(Long userId, String username, String participantRole, Long caseId) {
    }

    /** Issues a single-use activation code for a pre-registered OWNER/CLAIMANT. */
    @Transactional
    public Issued initiate(Long caseId, Long personId, String rawUsername, Long actorUserId) {
        caseAccess.requireCaseForUpdate(caseId);
        Person person = persons.findById(personId)
                .orElseThrow(() -> ResourceNotFoundException.of("Person", personId));
        if (!caseId.equals(person.caseId())) {
            throw new ValidationException("Stakeholder record does not belong to case " + caseId);
        }
        ParticipantRole role = roleFor(personId, caseId);
        requireUnambiguousOwner(caseId, role);
        CaseParticipant.requireOwnerSlotAvailable(participants.findByCaseId(caseId), role);
        requireVerified(person);
        Username username = Username.of(rawUsername);
        if (users.existsByUsername(username)) {
            throw new ValidationException("Username " + username.value() + " is already taken");
        }
        if (activations.existsPending(caseId, personId, role.name())) {
            throw new ValidationException(
                    "A pending activation already exists for this stakeholder; revoke it before issuing another");
        }
        if (hasActiveLink(caseId, personId, role)) {
            throw new ValidationException("This stakeholder record is already linked to an active account");
        }

        String code = newCode();
        Instant expiresAt = Instant.now().plus(Duration.ofHours(CODE_TTL_HOURS));
        StakeholderActivation saved = activations.save(StakeholderActivation.issue(
                caseId, personId, role, username.value(), sha256(code), expiresAt, MAX_ATTEMPTS, actorUserId));
        audit.record(AuditRecordRequest.successFor("STAKEHOLDER_ACTIVATION_ISSUED",
                new AuditSubject("cases", caseId.toString()), actorUserId));
        return new Issued(saved.id(), code, username.value(), role.name(), caseId, personId, expiresAt);
    }

    /**
     * Exchanges an activation code for credentials. The code is rate-limited and
     * single-use; the username and role were fixed when staff issued it.
     */
    @Transactional(noRollbackFor = ValidationException.class)
    public Activated activate(String rawCode, String rawPassword) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ValidationException("Invalid or expired activation code");
        }
        String hash = sha256(rawCode.trim());
        rateLimiter.check("stakeholder-activation:" + hash);

        StakeholderActivation activation = activations.findByTokenHash(hash)
                .orElseThrow(() -> new ValidationException("Invalid or expired activation code"));
        Instant now = Instant.now();
        if (!activation.isPending()) {
            throw new ValidationException("Invalid or expired activation code");
        }
        if (activation.isExpired(now)) {
            activation.expire();
            activations.save(activation);
            throw new ValidationException("Invalid or expired activation code");
        }

        String roleName = activation.participantRole().name();
        cases.findByIdForUpdate(activation.caseId())
                .orElseThrow(() -> ResourceNotFoundException.of("Case", activation.caseId()));
        Person person = persons.findById(activation.personId())
                .orElseThrow(() -> ResourceNotFoundException.of("Person", activation.personId()));
        if (!activation.caseId().equals(person.caseId())
                || roleFor(person.id(), activation.caseId()) != activation.participantRole()) {
            throw new ValidationException("The activation no longer matches its stakeholder record; ask staff to review it");
        }
        requireVerified(person);
        requireUnambiguousOwner(activation.caseId(), activation.participantRole());
        CaseParticipant.requireOwnerSlotAvailable(
                participants.findByCaseId(activation.caseId()), activation.participantRole());
        if (hasActiveLink(activation.caseId(), activation.personId(), activation.participantRole())) {
            throw new ValidationException("This stakeholder is already assigned to an active account; ask staff to review the assignment");
        }
        // Validate before entering the REQUIRED provisioning transaction. A failed
        // password attempt must persist the code's budget without marking that
        // transaction rollback-only. Provisioning checks the stored role again.
        try {
            passwordPolicy.validateStakeholder(rawPassword);
        } catch (ValidationException ex) {
            activation.registerFailure();
            activations.save(activation);
            throw ex;
        }
        var user = userAdminService.provision(activation.username(), rawPassword,
                displayNameFor(activation.personId()), null, roleName);
        Long userId = user.id();

        participants.save(CaseParticipant.assign(activation.caseId(), userId,
                activation.participantRole(), null, activation.personId(),
                VerificationStatus.VERIFIED, null, now));
        activation.consume(userId, now);
        activations.save(activation);
        // The audit service writes in a REQUIRES_NEW transaction, so it cannot
        // reference the just-provisioned user until this transaction commits.
        auditAfterCommit(activation.caseId(), userId);
        return new Activated(userId, activation.username(), roleName, activation.caseId());
    }

    private void auditAfterCommit(Long caseId, Long userId) {
        Runnable record = () -> audit.record(AuditRecordRequest.successFor(
                "STAKEHOLDER_ACTIVATION_CONSUMED", new AuditSubject("cases", caseId.toString()), userId));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    record.run();
                }
            });
        } else {
            record.run();
        }
    }

    private ParticipantRole roleFor(Long personId, Long caseId) {
        if (stakeholders.exists(caseId, personId, StakeholderRole.OWNER)) {
            return ParticipantRole.OWNER;
        }
        if (stakeholders.exists(caseId, personId, StakeholderRole.CLAIMANT)
                || stakeholders.exists(caseId, personId, StakeholderRole.VICTIM)) {
            return ParticipantRole.CLAIMANT;
        }
        throw new ValidationException(
                "Stakeholder record is neither an OWNER nor a CLAIMANT/VICTIM on this case");
    }

    private static void requireVerified(Person person) {
        if (person.verificationStatus() != VerificationStatus.VERIFIED) {
            throw new ValidationException(
                    "The stakeholder record is not verified; verify it before issuing or using an activation code");
        }
    }

    private void requireUnambiguousOwner(Long caseId, ParticipantRole role) {
        if (role == ParticipantRole.OWNER) {
            CaseStakeholder.requireUnambiguousOwner(stakeholders.findByCaseId(caseId));
        }
    }

    private boolean hasActiveLink(Long caseId, Long personId, ParticipantRole role) {
        List<CaseParticipant> links = participants.findByCaseId(caseId);
        return links.stream().anyMatch(link -> link.isActive()
                && role.equals(link.role())
                && personId.equals(link.personId()));
    }

    private String displayNameFor(Long personId) {
        return persons.findById(personId).map(p -> p.name().value()).orElse(null);
    }

    private String newCode() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
