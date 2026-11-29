package dev.alecescasa.schoolgate.audit;

import dev.alecescasa.schoolgate.config.TransactionConfig;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.UUID;

/**
 * Aspect-oriented programming (AOP): audit logging is a "cross-cutting concern" that many
 * services need, so it lives here once instead of being copied into each method.
 *
 * <p>Spring wraps every bean that has an {@link Audited} method in a proxy. After such a method
 * returns normally, the proxy calls {@link #audit}. If the method throws, nothing is logged.
 *
 * <p>The order matters: the transaction proxy runs first (outside), this aspect second (inside),
 * so the audit row is written in the same transaction as the change. If the audit write fails,
 * the whole change rolls back. See {@link TransactionConfig}.
 */
@Aspect
@Component
@Order(TransactionConfig.AUDIT_ORDER)
public class AuditAspect {

    private final AuditLogWriter writer;

    public AuditAspect(AuditLogWriter writer) {
        this.writer = writer;
    }

    // Pointcut "@annotation(audited)": run for every method carrying @Audited,
    // and hand the annotation itself to this method as the "audited" parameter.
    @AfterReturning(pointcut = "@annotation(audited)", returning = "result")
    public void audit(JoinPoint joinPoint, Audited audited, Object result) {
        String entityId;
        String details = joinPoint.getSignature().getName();

        if (result instanceof AuditDescribable describable) {
            entityId = String.valueOf(describable.auditId());
            String extra = describable.auditDetails();
            if (!extra.isBlank()) {
                details = details + ": " + extra;
            }
        } else {
            // Methods that return nothing (e.g. deactivate(UUID id)): use the first UUID argument.
            entityId = Arrays.stream(joinPoint.getArgs())
                    .filter(UUID.class::isInstance)
                    .map(String::valueOf)
                    .findFirst()
                    .orElse(null);
        }

        writer.write(audited.action(), audited.entity(), entityId, details);
    }
}
