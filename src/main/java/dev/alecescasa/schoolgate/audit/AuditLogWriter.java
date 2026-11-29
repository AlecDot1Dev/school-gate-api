package dev.alecescasa.schoolgate.audit;

import org.springframework.stereotype.Component;

/** Writes audit rows. A separate bean, so tests can replace it (e.g. to force a failure). */
@Component
public class AuditLogWriter {

    private final AuditEntryRepository repository;

    public AuditLogWriter(AuditEntryRepository repository) {
        this.repository = repository;
    }

    public void write(String action, String entity, String entityId, String details) {
        repository.save(new AuditEntry(action, entity, entityId, details));
    }
}
