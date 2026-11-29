package dev.alecescasa.schoolgate.sis;

import dev.alecescasa.schoolgate.audit.Audited;
import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Brings a school's student list in line with the outside SIS:
 * 1) fetch from the SIS (network, retried, no transaction open), then
 * 2) apply the changes in one transaction ({@link StudentSyncWriter}).
 */
@Service
public class SisSyncService {

    private final SchoolRepository schools;
    private final SisClient client;
    private final StudentSyncWriter writer;

    public SisSyncService(SchoolRepository schools, SisClient client, StudentSyncWriter writer) {
        this.schools = schools;
        this.client = client;
        this.writer = writer;
    }

    @Audited(action = "SIS_SYNC", entity = "school")
    public SyncResult sync(UUID schoolId) {
        if (!schools.existsById(schoolId)) {
            throw new NotFoundException("School not found: " + schoolId);
        }
        List<SisStudent> fromSis = client.fetchStudents(schoolId.toString());
        return writer.apply(schoolId, fromSis);
    }
}
