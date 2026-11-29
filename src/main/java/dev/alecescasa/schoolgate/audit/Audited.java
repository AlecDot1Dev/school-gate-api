package dev.alecescasa.schoolgate.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a service method whose successful calls are written to the audit log.
 * The method itself contains no audit code: {@link AuditAspect} adds it from the outside.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME) // kept at runtime so the aspect can see it
public @interface Audited {

    /** What happened, e.g. "CREATE" or "CHECK_IN". */
    String action();

    /** What it happened to, e.g. "student". */
    String entity();
}
