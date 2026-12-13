package com.tribunaltrack.forms.app.support;

import com.tribunaltrack.forms.domain.model.FormCopy;
import com.tribunaltrack.forms.domain.repository.FormCopyRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory {@link FormCopyRepository} fake for unit tests. */
public class InMemoryFormCopyRepository implements FormCopyRepository {

    private final Map<Long, FormCopy> store = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public FormCopy save(FormCopy copy) {
        if (copy.id() == null) {
            FormCopy persisted = FormCopy.rehydrate(sequence.incrementAndGet(),
                    copy.formSubmissionId(), copy.caseId(), copy.recipientKind(),
                    copy.recipientUserId(), copy.recipientLabel(), copy.status(),
                    copy.deliveredAt(), copy.acknowledgedAt(), copy.lastError());
            store.put(persisted.id(), persisted);
            return persisted;
        }
        store.put(copy.id(), copy);
        return copy;
    }

    @Override
    public Optional<FormCopy> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<FormCopy> findByFormSubmissionId(Long formSubmissionId) {
        return store.values().stream()
                .filter(c -> c.formSubmissionId().equals(formSubmissionId))
                .toList();
    }

    @Override
    public List<FormCopy> findByCaseId(Long caseId) {
        return store.values().stream().filter(c -> c.caseId().equals(caseId)).toList();
    }

    @Override
    public List<FormCopy> findByRecipientUserId(Long recipientUserId) {
        return store.values().stream()
                .filter(c -> recipientUserId.equals(c.recipientUserId()))
                .toList();
    }
}
