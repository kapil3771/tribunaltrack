package com.tribunaltrack.audit.infra.aop;

import com.tribunaltrack.audit.app.AuditRecordRequest;
import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * Satisfies Blueprint §10 ("Retrieval ... access logged to audit") without
 * modifying the Documents bounded context: the audit context observes the
 * existing download endpoint instead of asking Documents to publish or call
 * anything.
 *
 * <p>This is the only success-path AOP capture, because document retrieval is
 * the only audited operation with no paired domain event; every other success
 * row comes from {@code AuditEventListener}. The two sets are disjoint, so no
 * operation is audited twice.
 */
@Aspect
@Component
public class DocumentRetrievalAuditAspect {

    private static final String DOWNLOAD_POINTCUT =
            "execution(* com.tribunaltrack.documents.api.DocumentController.download(..))";

    private final AuditService audit;

    public DocumentRetrievalAuditAspect(AuditService audit) {
        this.audit = audit;
    }

    @AfterReturning(DOWNLOAD_POINTCUT)
    public void captureRetrieval(JoinPoint joinPoint) {
        Object[] arguments = joinPoint.getArgs();
        if (arguments.length == 0 || arguments[0] == null) {
            return;
        }
        AuditSubject subject = new AuditSubject("documents", String.valueOf(arguments[0]));
        audit.record(AuditRecordRequest.success("DOCUMENT_RETRIEVED", subject));
    }
}
