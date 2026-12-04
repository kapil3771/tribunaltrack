package com.tribunaltrack.forms.infra.persistence;

import com.tribunaltrack.forms.domain.model.FormCopy;
import com.tribunaltrack.forms.domain.repository.FormCopyRepository;
import com.tribunaltrack.forms.domain.vo.CopyRecipientKind;
import com.tribunaltrack.forms.domain.vo.CopyStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class FormCopyPersistenceAdapter implements FormCopyRepository {

    private final FormCopyJpaRepository copies;

    public FormCopyPersistenceAdapter(FormCopyJpaRepository copies) {
        this.copies = copies;
    }

    @Override
    public FormCopy save(FormCopy copy) {
        FormCopyJpaEntity entity = copy.id() == null
                ? new FormCopyJpaEntity()
                : copies.findById(copy.id()).orElseGet(FormCopyJpaEntity::new);
        entity.setFormSubmissionId(copy.formSubmissionId());
        entity.setCaseId(copy.caseId());
        entity.setRecipientKind(copy.recipientKind().name());
        entity.setRecipientUserId(copy.recipientUserId());
        entity.setRecipientLabel(copy.recipientLabel());
        entity.setStatus(copy.status().name());
        entity.setDeliveredAt(copy.deliveredAt());
        entity.setAcknowledgedAt(copy.acknowledgedAt());
        entity.setLastError(copy.lastError());
        return toDomain(copies.save(entity));
    }

    @Override
    public Optional<FormCopy> findById(Long id) {
        return copies.findById(id).map(FormCopyPersistenceAdapter::toDomain);
    }

    @Override
    public List<FormCopy> findByFormSubmissionId(Long formSubmissionId) {
        return copies.findByFormSubmissionIdOrderById(formSubmissionId).stream()
                .map(FormCopyPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<FormCopy> findByCaseId(Long caseId) {
        return copies.findByCaseIdOrderById(caseId).stream()
                .map(FormCopyPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<FormCopy> findByRecipientUserId(Long recipientUserId) {
        return copies.findByRecipientUserIdOrderById(recipientUserId).stream()
                .map(FormCopyPersistenceAdapter::toDomain).toList();
    }

    private static FormCopy toDomain(FormCopyJpaEntity entity) {
        return FormCopy.rehydrate(
                entity.getId(),
                entity.getFormSubmissionId(),
                entity.getCaseId(),
                CopyRecipientKind.from(entity.getRecipientKind()),
                entity.getRecipientUserId(),
                entity.getRecipientLabel(),
                CopyStatus.valueOf(entity.getStatus()),
                entity.getDeliveredAt(),
                entity.getAcknowledgedAt(),
                entity.getLastError());
    }
}
