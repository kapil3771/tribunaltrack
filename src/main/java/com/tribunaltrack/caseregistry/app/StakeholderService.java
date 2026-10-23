package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.audit.app.AuditRecordRequest;
import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.caseregistry.app.CaseCommands.PersonDetails;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.AadhaarRef;
import com.tribunaltrack.caseregistry.domain.vo.Address;
import com.tribunaltrack.caseregistry.domain.vo.ContactInfo;
import com.tribunaltrack.caseregistry.domain.vo.PanRef;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stakeholder management (Blueprint §6 Case Registry {@code StakeholderService};
 * §5 Stakeholders GET/POST/PUT/DELETE). Owns the {@link Person} lifecycle within a
 * case boundary and the {@link CaseStakeholder} role junction linking persons to
 * the case. A person is always captured under an existing case, and role links are
 * added/removed rather than mutated (the junction key is the triple).
 */
@Service
public class StakeholderService {

    private final PersonRepository personRepository;
    private final CaseStakeholderRepository stakeholderRepository;
    private final CaseAccessService caseAccessService;
    private final AuditService audit;
    private com.tribunaltrack.documents.app.DocumentRetrievalService correctionDocuments;
    private com.tribunaltrack.shared.security.pii.PiiCipher correctionCipher;
    private org.springframework.context.ApplicationEventPublisher correctionEvents;
    private tools.jackson.databind.ObjectMapper correctionMapper;

    public StakeholderService(
            PersonRepository personRepository,
            CaseStakeholderRepository stakeholderRepository,
            CaseAccessService caseAccessService,
            AuditService audit) {
        this.personRepository = personRepository;
        this.stakeholderRepository = stakeholderRepository;
        this.caseAccessService = caseAccessService;
        this.audit = audit;
    }

    @org.springframework.beans.factory.annotation.Autowired
    void configureCorrections(com.tribunaltrack.documents.app.DocumentRetrievalService documents,
            com.tribunaltrack.shared.security.pii.PiiCipher cipher,
            org.springframework.context.ApplicationEventPublisher events, tools.jackson.databind.ObjectMapper mapper) {
        this.correctionDocuments = documents; this.correctionCipher = cipher;
        this.correctionEvents = events; this.correctionMapper = mapper;
    }

    /** Additive, audited correction route. Retains identity references, person id, role links and assignments. */
    @Transactional
    public Person correctPerson(Long caseId, Long personId, String name, String address, String mobile,
            String email, String reason, Long evidenceDocumentId, Long actorUserId) {
        caseAccessService.requireCaseForUpdate(caseId);
        Person person = getPerson(personId);
        caseAccessService.requireCaseAndChild(caseId, person.caseId(), "Person", personId);
        if (reason == null || reason.isBlank() || reason.length() > 1000)
            throw new ValidationException("A correction reason of at most 1000 characters is required");
        if (evidenceDocumentId == null) throw new ValidationException("Select the supporting discrepancy document");
        var evidence = correctionDocuments.get(evidenceDocumentId);
        caseAccessService.requireChildInCase(caseId, evidence.caseId(), "Document", evidenceDocumentId);
        if (evidence.latestVersionNumber() < 1 || evidence.status() != com.tribunaltrack.documents.domain.vo.DocumentStatus.AVAILABLE)
            throw new ValidationException("Correction evidence must be an available uploaded document");
        String before = encryptedCorrection(person, reason, evidenceDocumentId);
        person.updateDetails(PersonName.of(name), Address.of(address), ContactInfo.of(mobile, email), person.aadhaar(), person.pan());
        Person saved = personRepository.save(person);
        String after = encryptedCorrection(saved, reason, evidenceDocumentId);
        correctionEvents.publishEvent(new com.tribunaltrack.caseregistry.domain.event.StakeholderCorrectedEvent(
                personId, caseId, actorUserId, before, after));
        return saved;
    }

    private String encryptedCorrection(Person person, String reason, Long evidenceDocumentId) {
        java.util.Map<String, Object> snapshot = new java.util.LinkedHashMap<>();
        snapshot.put("name", person.name().value());
        snapshot.put("address", person.address() == null ? null : person.address().value());
        snapshot.put("mobile", person.contactInfo().mobileNumber()); snapshot.put("email", person.contactInfo().email());
        snapshot.put("verificationStatus", person.verificationStatus().name());
        snapshot.put("verifiedAt", person.verifiedAt()); snapshot.put("verifiedBy", person.verifiedBy());
        snapshot.put("reason", reason.trim()); snapshot.put("evidenceDocumentId", evidenceDocumentId);
        return correctionCipher.encrypt(correctionMapper.writeValueAsString(snapshot), "stakeholder-correction:" + person.id());
    }

    /** Records a new person under a case and links them in the given role. */
    @Transactional
    public Person addStakeholder(Long caseId, String role, PersonDetails details) {
        caseAccessService.requireCaseForUpdate(caseId);
        StakeholderRole stakeholderRole = StakeholderRole.from(role);
        rejectAdditionalOwner(caseId, stakeholderRole);
        Person person = Person.record(
                caseId,
                PersonName.of(details.name()),
                Address.of(details.address()),
                ContactInfo.of(details.mobile(), details.email()),
                details.aadhaar() == null || details.aadhaar().isBlank()
                        ? null
                        : AadhaarRef.of(details.aadhaar()),
                details.pan() == null || details.pan().isBlank()
                        ? null
                        : PanRef.of(details.pan()));
        rejectDuplicate(caseId, person);
        Person saved = personRepository.save(person);
        stakeholderRepository.save(CaseStakeholder.of(caseId, saved.id(), stakeholderRole));
        return saved;
    }

    /**
     * Explicitly verifies a person's identity for this case. The caller's
     * authority and record scope are enforced at the controller/service boundary;
     * merely entering the record never verifies it.
     */
    @Transactional
    public Person verifyPerson(Long caseId, Long personId, Long actorUserId) {
        caseAccessService.requireCaseForUpdate(caseId);
        Person person = getPerson(personId);
        caseAccessService.requireCaseAndChild(caseId, person.caseId(), "Person", personId);
        boolean changed = person.verify(actorUserId, Instant.now());
        Person saved = personRepository.save(person);
        if (changed) {
            audit.record(AuditRecordRequest.successFor("STAKEHOLDER_VERIFIED",
                    new AuditSubject("persons", personId.toString()), actorUserId));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Person> listPersons(Long caseId) {
        caseAccessService.requireCaseRead(caseId);
        return personRepository.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public List<CaseStakeholder> listStakeholders(Long caseId) {
        caseAccessService.requireCaseRead(caseId);
        return stakeholderRepository.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public Person getPerson(Long personId) {
        return personRepository
                .findById(personId)
                .orElseThrow(() -> ResourceNotFoundException.of("Person", personId));
    }

    /** Updates the mutable identity/contact details of a person. */
    @Transactional
    public Person updatePerson(Long caseId, Long personId, PersonDetails details) {
        caseAccessService.requireCaseForUpdate(caseId);
        Person person = getPerson(personId);
        caseAccessService.requireCaseAndChild(caseId, person.caseId(), "Person", personId);
        person.updateDetails(
                PersonName.of(details.name()),
                Address.of(details.address()),
                ContactInfo.of(details.mobile(), details.email()),
                details.aadhaar() == null || details.aadhaar().isBlank()
                        ? null
                        : AadhaarRef.of(details.aadhaar()),
                details.pan() == null || details.pan().isBlank()
                        ? null
                        : PanRef.of(details.pan()));
        return personRepository.save(person);
    }

    /** Adds an additional role link for an existing person on their case. */
    @Transactional
    public CaseStakeholder assignRole(Long caseId, Long personId, String role) {
        Person person = getPerson(personId);
        caseAccessService.requireCaseAndChild(caseId, person.caseId(), "Person", personId);
        caseAccessService.requireCaseForUpdate(caseId);
        StakeholderRole stakeholderRole = StakeholderRole.from(role);
        if (stakeholderRepository.exists(person.caseId(), personId, stakeholderRole)) {
            throw new ValidationException(
                    "Person already holds role " + stakeholderRole + " on this case");
        }
        rejectAdditionalOwner(caseId, stakeholderRole);
        return stakeholderRepository.save(
                CaseStakeholder.of(person.caseId(), personId, stakeholderRole));
    }

    /** Removes a single role link (the person record itself is retained). */
    @Transactional
    public void removeRole(Long caseId, Long personId, String role) {
        caseAccessService.requireCaseForUpdate(caseId);
        StakeholderRole stakeholderRole = StakeholderRole.from(role);
        if (!stakeholderRepository.exists(caseId, personId, stakeholderRole)) {
            throw ResourceNotFoundException.of(
                    "Stakeholder", caseId + "/" + personId + "/" + stakeholderRole);
        }
        stakeholderRepository.delete(caseId, personId, stakeholderRole);
    }

    private void requireCase(Long caseId) {
        caseAccessService.requireCase(caseId);
    }

    private void rejectAdditionalOwner(Long caseId, StakeholderRole role) {
        if (role != StakeholderRole.OWNER) {
            return;
        }
        List<CaseStakeholder> existing = stakeholderRepository.findByCaseId(caseId);
        CaseStakeholder.requireUnambiguousOwner(existing);
        if (existing.stream().anyMatch(link -> link.role() == StakeholderRole.OWNER)) {
            throw new ValidationException("This case already has an Owner record. "
                    + "Use the existing record or ask authorized staff to correct its details. "
                    + "Each case may have only one active Owner; additional Claimants are allowed.");
        }
    }

    /**
     * Rejects an accidental duplicate within the same case. Identity documents
     * are compared when both records carry them; otherwise the same name with the
     * same mobile number is treated as the same person. Duplicate messages never
     * repeat an Aadhaar or PAN value.
     */
    private void rejectDuplicate(Long caseId, Person candidate) {
        for (Person existing : personRepository.findByCaseId(caseId)) {
            boolean sameAadhaar = candidate.aadhaar() != null && existing.aadhaar() != null
                    && candidate.aadhaar().equals(existing.aadhaar());
            boolean samePan = candidate.pan() != null && existing.pan() != null
                    && candidate.pan().equals(existing.pan());
            String candidateMobile = candidate.contactInfo() == null
                    ? null : candidate.contactInfo().mobileNumber();
            String existingMobile = existing.contactInfo() == null
                    ? null : existing.contactInfo().mobileNumber();
            boolean sameNameAndMobile = candidateMobile != null
                    && candidateMobile.equals(existingMobile)
                    && candidate.name().value().equalsIgnoreCase(existing.name().value());
            if (sameAadhaar || samePan || sameNameAndMobile) {
                throw new ValidationException(
                        "A stakeholder with matching identity details already exists on this case. "
                                + "Use that record and add the required role instead of registering it again.");
            }
        }
    }
}
