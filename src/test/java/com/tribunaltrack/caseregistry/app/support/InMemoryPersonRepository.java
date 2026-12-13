package com.tribunaltrack.caseregistry.app.support;

import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory {@link PersonRepository} fake for unit tests. */
public class InMemoryPersonRepository implements PersonRepository {

    private final Map<Long, Person> store = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Person save(Person person) {
        Long id = person.id() == null ? sequence.incrementAndGet() : person.id();
        Person persisted = Person.rehydrate(
                id,
                person.caseId(),
                person.name(),
                person.address(),
                person.contactInfo(),
                person.aadhaar(),
                person.pan(),
                person.verificationStatus(),
                person.verifiedAt(),
                person.verifiedBy());
        store.put(id, persisted);
        return persisted;
    }

    @Override
    public Optional<Person> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Person> findByCaseId(Long caseId) {
        return store.values().stream().filter(p -> p.caseId().equals(caseId)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public void deleteById(Long id) {
        store.remove(id);
    }
}
