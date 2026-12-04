package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.Person;
import java.util.List;
import java.util.Optional;

/** Repository port for {@link Person} entities scoped to a case. */
public interface PersonRepository {

    Person save(Person person);

    Optional<Person> findById(Long id);

    List<Person> findByCaseId(Long caseId);

    void deleteById(Long id);
}
