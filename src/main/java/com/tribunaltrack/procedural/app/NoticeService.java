package com.tribunaltrack.procedural.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.procedural.domain.event.NoticeRecordedEvent;
import com.tribunaltrack.procedural.domain.event.NoticeStatusChangedEvent;
import com.tribunaltrack.procedural.domain.model.Notice;
import com.tribunaltrack.procedural.domain.repository.NoticeRepository;
import com.tribunaltrack.procedural.domain.vo.NoticeType;
import com.tribunaltrack.procedural.domain.vo.ServiceMethod;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Notice creation and service-of-process recording (PROC-001). */
@Service
public class NoticeService {

    private final NoticeRepository notices;
    private final ProceduralReferenceGuard references;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public NoticeService(
            NoticeRepository notices,
            ProceduralReferenceGuard references,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.notices = notices;
        this.references = references;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public Notice create(
            Long caseId, Long hearingId, Long orderId, NoticeType noticeType, String addressee,
            ServiceMethod serviceMethod, String remarks, Long actor) {
        caseAccess.requireCase(caseId);
        references.requireHearing(caseId, hearingId);
        references.requireOrder(caseId, orderId);
        Notice saved = notices.save(Notice.draft(
                caseId, hearingId, orderId, noticeType, addressee, serviceMethod, remarks, actor));
        events.publishEvent(new NoticeRecordedEvent(saved.id(), saved.caseId()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Notice get(Long noticeId) {
        Notice notice = require(noticeId);
        caseAccess.requireCaseRead(notice.caseId());
        return notice;
    }

    @Transactional(readOnly = true)
    public List<Notice> listByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return notices.findByCaseId(caseId);
    }

    @Transactional
    public Notice issue(Long noticeId, LocalDate issuedDate, String remarks, Long actor) {
        return transition(noticeId, "ISSUED", notice -> notice.issue(issuedDate, remarks, actor));
    }

    @Transactional
    public Notice serve(Long noticeId, LocalDate servedDate, String proofReference, Long actor) {
        return transition(noticeId, "SERVED", notice -> notice.markServed(servedDate, proofReference, actor));
    }

    @Transactional
    public Notice acknowledge(
            Long noticeId, LocalDate acknowledgementDate, String acknowledgementReference, Long actor) {
        return transition(noticeId, "ACKNOWLEDGED",
                notice -> notice.acknowledge(acknowledgementDate, acknowledgementReference, actor));
    }

    @Transactional
    public Notice fail(Long noticeId, String reason, Long actor) {
        return transition(noticeId, "FAILED", notice -> notice.markFailed(reason, actor));
    }

    @Transactional
    public Notice returnUnserved(Long noticeId, String reason, Long actor) {
        return transition(noticeId, "RETURNED_UNSERVED",
                notice -> notice.markReturnedUnserved(reason, actor));
    }

    private Notice transition(Long noticeId, String transition, Consumer<Notice> change) {
        Notice notice = require(noticeId);
        caseAccess.requireCase(notice.caseId());
        change.accept(notice);
        Notice saved = notices.save(notice);
        events.publishEvent(new NoticeStatusChangedEvent(
                saved.id(), saved.caseId(), transition, saved.status().name()));
        return saved;
    }

    private Notice require(Long noticeId) {
        return notices.findById(noticeId)
                .orElseThrow(() -> ResourceNotFoundException.of("Notice", noticeId));
    }
}
