package com.tribunaltrack.audit.infra.aop;

import com.tribunaltrack.audit.app.AuditFailureMapper;
import com.tribunaltrack.audit.app.AuditRecordRequest;
import com.tribunaltrack.audit.app.AuditService;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * The AOP half of the Blueprint's "AOP + events" audit requirement, scoped to
 * failures only (Blueprint §13: "All failures audited").
 *
 * <p>Splitting responsibility this way is what prevents duplicate rows: domain
 * events record successful domain facts, while this aspect records the failure
 * path, which by definition produces no committed event. Audit rows are written
 * in their own transaction by {@link AuditService}, so they survive the
 * rollback that the failing operation triggers.
 *
 * <p>Failures raised before a controller is invoked (for example 401/403 from
 * the security filter chain) are outside this pointcut; authentication failures
 * are handled by the Identity authentication flow instead.
 */
@Aspect
@Component
public class AuditFailureAspect {

    private final AuditService audit;
    private final AuditFailureMapper mapper;

    public AuditFailureAspect(AuditService audit, AuditFailureMapper mapper) {
        this.audit = audit;
        this.mapper = mapper;
    }

    @AfterThrowing(pointcut = "within(@org.springframework.web.bind.annotation.RestController *)",
            throwing = "failure")
    public void captureFailure(JoinPoint joinPoint, Throwable failure) {
        AuditRecordRequest request = mapper.map(joinPoint.getSignature().getDeclaringType().getSimpleName(),
                joinPoint.getSignature().getName(), joinPoint.getArgs(), failure);
        audit.record(request);
    }
}
