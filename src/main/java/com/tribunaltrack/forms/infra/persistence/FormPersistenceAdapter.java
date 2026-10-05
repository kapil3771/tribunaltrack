package com.tribunaltrack.forms.infra.persistence;

import com.tribunaltrack.forms.domain.model.FormFieldProjection;
import com.tribunaltrack.forms.domain.model.FormStatus;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormProjectionRepository;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class FormPersistenceAdapter implements FormSubmissionRepository, FormProjectionRepository {
    private final FormSubmissionJpaRepository submissions;
    private final FormLockJpaRepository locks;
    private final FormProjectionJpaRepository projections;

    public FormPersistenceAdapter(FormSubmissionJpaRepository submissions,
            FormLockJpaRepository locks, FormProjectionJpaRepository projections) {
        this.submissions = submissions;
        this.locks = locks;
        this.projections = projections;
    }

    @Override
    public FormSubmission save(FormSubmission value) {
        FormSubmissionJpaEntity entity = new FormSubmissionJpaEntity();
        entity.setCaseId(value.caseId());
        entity.setFormNumber(value.formNumber().name());
        entity.setPayloadJson(value.payloadJson());
        entity.setSubmittedBy(value.submittedBy());
        entity.setSubmittedAt(value.submittedAt());
        entity.setStatus(value.status().name());
        entity.setInsurancePolicyId(value.insurancePolicyId());
        entity = submissions.save(entity);

        FormLockJpaEntity lock = new FormLockJpaEntity();
        lock.setFormSubmissionId(entity.getId());
        lock.setLockedAt(value.lock().lockedAt());
        lock.setLockedBy(value.lock().lockedBy());
        locks.save(lock);
        return toDomain(entity, lock);
    }

    @Override
    public Optional<FormSubmission> findById(Long id) {
        return submissions.findById(id).flatMap(this::withLock);
    }

    @Override
    public Optional<FormSubmission> findByCaseIdAndFormNumber(Long caseId, FormNumber number) {
        return submissions.findByCaseIdAndFormNumber(caseId, number.name()).flatMap(this::withLock);
    }

    @Override
    public List<FormSubmission> findByCaseId(Long caseId) {
        return submissions.findByCaseIdOrderBySubmittedAt(caseId).stream()
                .map(this::requireLock).toList();
    }

    @Override
    public boolean existsByCaseIdAndFormNumber(Long caseId, FormNumber number) {
        return submissions.existsByCaseIdAndFormNumber(caseId, number.name());
    }

    @Override
    public void replaceForSubmission(Long submissionId, List<FormFieldProjection> fields) {
        projections.deleteByFormSubmissionId(submissionId);
        projections.saveAll(fields.stream().map(field -> toEntity(submissionId, field)).toList());
    }

    @Override
    public List<FormFieldProjection> findBySubmissionId(Long submissionId) {
        return projections.findByFormSubmissionIdOrderByFieldPath(submissionId).stream()
                .map(entity -> new FormFieldProjection(
                        entity.getFieldPath(), entity.getValueType(), entity.getValueText()))
                .toList();
    }

    private Optional<FormSubmission> withLock(FormSubmissionJpaEntity entity) {
        return locks.findById(entity.getId()).map(lock -> toDomain(entity, lock));
    }

    private FormSubmission requireLock(FormSubmissionJpaEntity entity) {
        return withLock(entity).orElseThrow(() -> new IllegalStateException(
                "Missing form lock for submission " + entity.getId()));
    }

    private FormSubmission toDomain(FormSubmissionJpaEntity entity, FormLockJpaEntity lock) {
        return FormSubmission.rehydrate(entity.getId(), entity.getCaseId(),
                FormNumber.from(entity.getFormNumber()), entity.getPayloadJson(),
                entity.getSubmittedBy(), entity.getSubmittedAt(),
                FormStatus.valueOf(entity.getStatus()), lock.getLockedAt(), lock.getLockedBy(),
                entity.getInsurancePolicyId());
    }

    private FormProjectionJpaEntity toEntity(Long submissionId, FormFieldProjection field) {
        FormProjectionJpaEntity entity = new FormProjectionJpaEntity();
        entity.setFormSubmissionId(submissionId);
        entity.setFieldPath(field.fieldPath());
        entity.setValueType(field.valueType());
        entity.setValueText(field.valueText());
        return entity;
    }
}
