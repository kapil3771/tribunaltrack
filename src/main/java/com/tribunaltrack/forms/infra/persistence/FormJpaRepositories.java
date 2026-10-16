package com.tribunaltrack.forms.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface FormSubmissionJpaRepository extends JpaRepository<FormSubmissionJpaEntity, Long> {
    Optional<FormSubmissionJpaEntity> findByCaseIdAndFormNumber(Long caseId, String formNumber);
    List<FormSubmissionJpaEntity> findByCaseIdOrderBySubmittedAt(Long caseId);
    boolean existsByCaseIdAndFormNumber(Long caseId, String formNumber);
}

interface FormLockJpaRepository extends JpaRepository<FormLockJpaEntity, Long> {
}

interface FormCopyJpaRepository extends JpaRepository<FormCopyJpaEntity, Long> {
    List<FormCopyJpaEntity> findByFormSubmissionIdOrderById(Long formSubmissionId);
    List<FormCopyJpaEntity> findByCaseIdOrderById(Long caseId);
    List<FormCopyJpaEntity> findByRecipientUserIdOrderById(Long recipientUserId);
}

interface FormProjectionJpaRepository extends JpaRepository<FormProjectionJpaEntity, Long> {
    List<FormProjectionJpaEntity> findByFormSubmissionIdOrderByFieldPath(Long submissionId);
    void deleteByFormSubmissionId(Long submissionId);
}
