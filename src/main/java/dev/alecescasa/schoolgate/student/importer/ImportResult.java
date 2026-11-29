package dev.alecescasa.schoolgate.student.importer;

import dev.alecescasa.schoolgate.audit.AuditDescribable;

import java.util.List;

/**
 * What an import did. "skipped" rows were read but not imported; "notes" says why (first 50).
 *
 * @param jobExecutionId the Spring Batch run, for tracing in the BATCH_* tables
 * @param error          why the job stopped, if it failed (e.g. a line with the wrong column count)
 */
public record ImportResult(long jobExecutionId, String status, long read, long imported, long skipped,
                           List<String> notes, String error) implements AuditDescribable {

    @Override
    public Object auditId() {
        return "job-" + jobExecutionId;
    }

    @Override
    public String auditDetails() {
        return status + ", imported " + imported + ", skipped " + skipped;
    }
}
