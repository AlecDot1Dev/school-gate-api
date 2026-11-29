package dev.alecescasa.schoolgate.audit;

/** A result that can tell the audit log which record it is about. */
public interface AuditDescribable {

    /** The id of the record the action was about. */
    Object auditId();

    /** A short, non-personal note for the log. */
    default String auditDetails() {
        return "";
    }
}
