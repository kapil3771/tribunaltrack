package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.infra.persistence.PersonJpaEntity;
import com.tribunaltrack.caseregistry.infra.persistence.PersonJpaRepository;
import com.tribunaltrack.caseregistry.infra.persistence.mapper.PersonPersistenceMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** JPA adapter implementing the {@link PersonRepository} domain port. */
@Repository
public class PersonRepositoryAdapter implements PersonRepository {

    private final PersonJpaRepository jpa;

    public PersonRepositoryAdapter(PersonJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Person save(Person person) {
        PersonJpaEntity entity;
        if (person.id() == null) {
            entity = PersonPersistenceMapper.toNewEntity(person);
        } else {
            entity = jpa.findById(person.id())
                    .orElseGet(() -> PersonPersistenceMapper.toNewEntity(person));
            PersonPersistenceMapper.applyToEntity(person, entity);
        }
        return PersonPersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Person> findById(Long id) {
        return jpa.findById(id).map(PersonPersistenceMapper::toDomain);
    }

    @Override
    public List<Person> findByCaseId(Long caseId) {
        return jpa.findByCaseId(caseId).stream().map(PersonPersistenceMapper::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
