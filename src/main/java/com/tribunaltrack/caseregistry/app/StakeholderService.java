package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.app.CaseCommands.PersonDetails;
import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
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

    private final CaseRepository caseRepository;
    private final PersonRepository personRepository;
    private final CaseStakeholderRepository stakeholderRepository;

    public StakeholderService(
            CaseRepository caseRepository,
            PersonRepository personRepository,
            CaseStakeholderRepository stakeholderRepository) {
        this.caseRepository = caseRepository;
        this.personRepository = personRepository;
        this.stakeholderRepository = stakeholderRepository;
    }

    /** Records a new person under a case and links them in the given role. */
    @Transactional
    public Person addStakeholder(Long caseId, String role, PersonDetails details) {
        requireCase(caseId);
        StakeholderRole stakeholderRole = StakeholderRole.from(role);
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
        Person saved = personRepository.save(person);
        stakeholderRepository.save(CaseStakeholder.of(caseId, saved.id(), stakeholderRole));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Person> listPersons(Long caseId) {
        requireCase(caseId);
        return personRepository.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public List<CaseStakeholder> listStakeholders(Long caseId) {
        requireCase(caseId);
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
    public Person updatePerson(Long personId, PersonDetails details) {
        Person person = getPerson(personId);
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
    public CaseStakeholder assignRole(Long personId, String role) {
        Person person = getPerson(personId);
        StakeholderRole stakeholderRole = StakeholderRole.from(role);
        if (stakeholderRepository.exists(person.caseId(), personId, stakeholderRole)) {
            throw new ValidationException(
                    "Person already holds role " + stakeholderRole + " on this case");
        }
        return stakeholderRepository.save(
                CaseStakeholder.of(person.caseId(), personId, stakeholderRole));
    }

    /** Removes a single role link (the person record itself is retained). */
    @Transactional
    public void removeRole(Long caseId, Long personId, String role) {
        requireCase(caseId);
        StakeholderRole stakeholderRole = StakeholderRole.from(role);
        if (!stakeholderRepository.exists(caseId, personId, stakeholderRole)) {
            throw ResourceNotFoundException.of(
                    "Stakeholder", caseId + "/" + personId + "/" + stakeholderRole);
        }
        stakeholderRepository.delete(caseId, personId, stakeholderRole);
    }

    private void requireCase(Long caseId) {
        if (!caseRepository.findById(caseId).isPresent()) {
            throw ResourceNotFoundException.of("Case", caseId);
        }
    }
}
