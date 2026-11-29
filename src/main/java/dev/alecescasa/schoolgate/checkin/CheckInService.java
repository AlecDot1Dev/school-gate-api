package dev.alecescasa.schoolgate.checkin;

import dev.alecescasa.schoolgate.attendance.AttendanceRecord;
import dev.alecescasa.schoolgate.attendance.AttendanceRecordRepository;
import dev.alecescasa.schoolgate.attendance.AttendanceStatus;
import dev.alecescasa.schoolgate.audit.Audited;
import dev.alecescasa.schoolgate.checkin.CheckInDtos.CheckInRequest;
import dev.alecescasa.schoolgate.checkin.CheckInDtos.CheckInResponse;
import dev.alecescasa.schoolgate.checkin.CheckInRules.Decision;
import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.Gate;
import dev.alecescasa.schoolgate.school.GateRepository;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * Records a scan. One call writes up to three rows, and they must succeed or fail together:
 * <ol>
 *   <li>the check-in,</li>
 *   <li>the student's attendance record for the day (created or updated),</li>
 *   <li>the audit row (written by the audit aspect around this method).</li>
 * </ol>
 * {@code @Transactional} makes that one database transaction: if any step throws, all of it rolls
 * back and nothing is half-saved.
 */
@Service
public class CheckInService {

    /** A device clock that runs fast can't put a scan in the future by more than this. */
    private static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    private final GateRepository gates;
    private final StudentRepository students;
    private final CheckInRepository checkIns;
    private final AttendanceRecordRepository attendance;
    private final CheckInRules rules;
    private final Clock clock;

    public CheckInService(GateRepository gates, StudentRepository students, CheckInRepository checkIns,
                          AttendanceRecordRepository attendance, CheckInRules rules, Clock clock) {
        this.gates = gates;
        this.students = students;
        this.checkIns = checkIns;
        this.attendance = attendance;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional
    @Audited(action = "CHECK_IN", entity = "check_in")
    public CheckInResponse checkIn(CheckInRequest request) {
        Gate gate = gates.findById(request.gateId())
                .filter(Gate::isActive)
                .orElseThrow(() -> new NotFoundException("Gate not found: " + request.gateId()));
        School school = gate.getSchool();

        // Idempotency: the device re-sent a scan we already have, so return the same answer.
        Optional<CheckIn> existing = checkIns.findBySchoolIdAndClientId(school.getId(), request.clientId());
        if (existing.isPresent()) {
            return CheckInResponse.from(existing.get(), true);
        }

        // Locks the student's row until commit, so two gates can't both count the same arrival.
        Student student = students.findByTokenForUpdate(school.getId(), request.token().toUpperCase(Locale.ROOT))
                .filter(Student::isActive)
                .orElseThrow(() -> new NotFoundException("Unknown or inactive ID card"));

        Instant scannedAt = scanTime(request.scannedAt());
        Instant lastCounted = checkIns.findLastCounted(student.getId(), scannedAt)
                .map(CheckIn::getScannedAt)
                .orElse(null);
        Decision decision = rules.decide(school.settings(), scannedAt, lastCounted);

        CheckIn checkIn = checkIns.save(new CheckIn(school, gate, student, request.clientId(),
                decision.direction(), decision.outcome(), scannedAt, decision.schoolDay()));
        updateAttendance(school, student, decision, scannedAt);
        return CheckInResponse.from(checkIn, false);
    }

    private void updateAttendance(School school, Student student, Decision decision, Instant at) {
        Optional<AttendanceRecord> record = attendance.findByStudentIdAndDate(student.getId(), decision.schoolDay());
        switch (decision.outcome()) {
            case ON_TIME, LATE -> {
                AttendanceStatus status = decision.outcome() == CheckInOutcome.LATE
                        ? AttendanceStatus.LATE
                        : AttendanceStatus.PRESENT;
                record.ifPresentOrElse(
                        existing -> existing.recordArrival(at, status),
                        () -> attendance.save(new AttendanceRecord(school, student, decision.schoolDay(), status, at)));
            }
            case OUT -> record.ifPresent(existing -> existing.recordDeparture(at));
            case REPEAT -> {
                // A repeat changes nothing.
            }
        }
    }

    private Instant scanTime(Instant requested) {
        Instant now = clock.instant();
        if (requested == null) {
            return now;
        }
        Instant latestAllowed = now.plus(MAX_CLOCK_SKEW);
        return requested.isAfter(latestAllowed) ? latestAllowed : requested;
    }
}
