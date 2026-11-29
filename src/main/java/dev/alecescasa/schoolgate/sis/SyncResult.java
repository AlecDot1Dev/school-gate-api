package dev.alecescasa.schoolgate.sis;

import dev.alecescasa.schoolgate.audit.AuditDescribable;

import java.util.UUID;

/**
 * What a sync changed.
 *
 * @param notInSis students we have that the SIS didn't list (left as they are, for a person to check)
 * @param rejected SIS entries we couldn't use (no student number or last name)
 */
public record SyncResult(UUID schoolId, int created, int updated, int unchanged, int notInSis, int rejected)
        implements AuditDescribable {

    @Override
    public Object auditId() {
        return schoolId;
    }

    @Override
    public String auditDetails() {
        return "created " + created + ", updated " + updated + ", unchanged " + unchanged;
    }
}
