package dev.alecescasa.schoolgate.checkin;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CheckInRepository extends JpaRepository<CheckIn, UUID> {

    Optional<CheckIn> findBySchoolIdAndClientId(UUID schoolId, UUID clientId);

    Optional<CheckIn> findFirstByStudentIdAndOutcomeNotAndScannedAtLessThanEqualOrderByScannedAtDesc(
            UUID studentId, CheckInOutcome excluded, Instant at);

    /** The student's latest scan that counted (not a repeat) at or before the given time. */
    default Optional<CheckIn> findLastCounted(UUID studentId, Instant at) {
        return findFirstByStudentIdAndOutcomeNotAndScannedAtLessThanEqualOrderByScannedAtDesc(
                studentId, CheckInOutcome.REPEAT, at);
    }
}
