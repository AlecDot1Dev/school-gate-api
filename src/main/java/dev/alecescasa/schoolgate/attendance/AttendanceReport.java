package dev.alecescasa.schoolgate.attendance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** GET /api/attendance: one school day, every active student, with totals. */
public record AttendanceReport(UUID schoolId, LocalDate date, Totals totals, List<Row> students) {

    public record Totals(long present, long late, long absent) {
    }

    public record Row(UUID studentId, String studentNumber, String name, String gradeLevel,
                      String section, AttendanceStatus status, Instant firstIn, Instant lastOut) {
    }
}
