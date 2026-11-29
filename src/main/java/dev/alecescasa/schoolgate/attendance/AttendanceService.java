package dev.alecescasa.schoolgate.attendance;

import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AttendanceService {

    private final SchoolRepository schools;
    private final StudentRepository students;
    private final AttendanceRecordRepository records;

    public AttendanceService(SchoolRepository schools, StudentRepository students, AttendanceRecordRepository records) {
        this.schools = schools;
        this.students = students;
        this.records = records;
    }

    /**
     * Two queries, joined in memory: the school's active students, and that day's records.
     * A student with no record is absent. (One query per student would be the "N+1" problem.)
     */
    public AttendanceReport report(UUID schoolId, LocalDate date) {
        if (!schools.existsById(schoolId)) {
            throw new NotFoundException("School not found: " + schoolId);
        }

        Map<UUID, AttendanceRecord> byStudent = records.findBySchoolIdAndDate(schoolId, date).stream()
                .collect(Collectors.toMap(r -> r.getStudent().getId(), Function.identity()));

        List<AttendanceReport.Row> rows = students.findBySchoolIdAndActiveTrueOrderByLastNameAscFirstNameAsc(schoolId)
                .stream()
                .map(student -> toRow(student, byStudent.get(student.getId())))
                .toList();

        Map<AttendanceStatus, Long> counts = rows.stream()
                .collect(Collectors.groupingBy(AttendanceReport.Row::status, Collectors.counting()));
        AttendanceReport.Totals totals = new AttendanceReport.Totals(
                counts.getOrDefault(AttendanceStatus.PRESENT, 0L),
                counts.getOrDefault(AttendanceStatus.LATE, 0L),
                counts.getOrDefault(AttendanceStatus.ABSENT, 0L));

        return new AttendanceReport(schoolId, date, totals, rows);
    }

    private static AttendanceReport.Row toRow(Student s, AttendanceRecord record) {
        if (record == null) {
            return new AttendanceReport.Row(s.getId(), s.getStudentNumber(), s.fullName(), s.getGradeLevel(),
                    s.getSection(), AttendanceStatus.ABSENT, null, null);
        }
        return new AttendanceReport.Row(s.getId(), s.getStudentNumber(), s.fullName(), s.getGradeLevel(),
                s.getSection(), record.getStatus(), record.getFirstIn(), record.getLastOut());
    }
}
