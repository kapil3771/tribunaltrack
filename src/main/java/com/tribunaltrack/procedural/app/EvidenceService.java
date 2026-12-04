package com.tribunaltrack.procedural.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.procedural.domain.event.EvidenceRecordedEvent;
import com.tribunaltrack.procedural.domain.model.EvidenceRecord;
import com.tribunaltrack.procedural.domain.model.ExaminationRecord;
import com.tribunaltrack.procedural.domain.repository.EvidenceRecordRepository;
import com.tribunaltrack.procedural.domain.repository.ExaminationRecordRepository;
import com.tribunaltrack.procedural.domain.vo.EvidenceType;
import com.tribunaltrack.procedural.domain.vo.ExaminationType;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Evidence recording and examination (PROC-005). */
@Service
public class EvidenceService {

    private final EvidenceRecordRepository evidence;
    private final ExaminationRecordRepository examinations;
    private final ProceduralReferenceGuard references;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public EvidenceService(
            EvidenceRecordRepository evidence,
            ExaminationRecordRepository examinations,
            ProceduralReferenceGuard references,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.evidence = evidence;
        this.examinations = examinations;
        this.references = references;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public EvidenceRecord recordEvidence(
            Long caseId, Long hearingId, EvidenceType evidenceType, String title, String description,
            String exhibitMark, String source, Long referenceDocumentId, LocalDate recordedOn, Long actor) {
        caseAccess.requireCase(caseId);
        references.requireHearing(caseId, hearingId);
        references.requireDocument(caseId, referenceDocumentId);
        EvidenceRecord saved = evidence.save(EvidenceRecord.record(
                caseId, hearingId, evidenceType, title, description, exhibitMark, source,
                referenceDocumentId, recordedOn, actor));
        events.publishEvent(new EvidenceRecordedEvent(
                saved.id(), saved.caseId(), saved.evidenceType().name()));
        return saved;
    }

    @Transactional
    public ExaminationRecord recordExamination(
            Long caseId, Long hearingId, ExaminationType examinationType, Long personId,
            String witnessName, String summary, LocalDate conductedOn, Long actor) {
        caseAccess.requireCase(caseId);
        references.requireHearing(caseId, hearingId);
        references.requirePerson(caseId, personId);
        return examinations.save(ExaminationRecord.record(
                caseId, hearingId, examinationType, personId, witnessName, summary, conductedOn, actor));
    }

    @Transactional(readOnly = true)
    public EvidenceRecord getEvidence(Long evidenceId) {
        EvidenceRecord record = evidence.findById(evidenceId)
                .orElseThrow(() -> ResourceNotFoundException.of("Evidence", evidenceId));
        caseAccess.requireCaseRead(record.caseId());
        return record;
    }

    @Transactional(readOnly = true)
    public List<EvidenceRecord> listEvidenceByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return evidence.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public ExaminationRecord getExamination(Long examinationId) {
        ExaminationRecord record = examinations.findById(examinationId)
                .orElseThrow(() -> ResourceNotFoundException.of("Examination", examinationId));
        caseAccess.requireCaseRead(record.caseId());
        return record;
    }

    @Transactional(readOnly = true)
    public List<ExaminationRecord> listExaminationsByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return examinations.findByCaseId(caseId);
    }
}
