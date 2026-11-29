package dev.alecescasa.schoolgate.sis;

import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Applies the SIS's student list to our database in ONE transaction: all changes or none.
 *
 * <p>Why a separate bean from {@link SisSyncService}? The network call must happen <i>before</i> the
 * transaction starts (never hold a database transaction open while waiting on another system).
 * If both methods were in one class, calling the @Transactional method from the other would skip
 * Spring's proxy (the "self-invocation" trap) and there would be no transaction at all.
 */
@Component
public class StudentSyncWriter {

    private final SchoolRepository schools;
    private final StudentRepository students;
    private final QrTokenGenerator tokens;

    public StudentSyncWriter(SchoolRepository schools, StudentRepository students, QrTokenGenerator tokens) {
        this.schools = schools;
        this.students = students;
        this.tokens = tokens;
    }

    @Transactional
    public SyncResult apply(UUID schoolId, List<SisStudent> fromSis) {
        School school = schools.getReferenceById(schoolId);
        Map<String, Student> ours = students.findBySchoolIdOrderByLastNameAscFirstNameAsc(schoolId).stream()
                .collect(Collectors.toMap(Student::getStudentNumber, Function.identity()));

        int created = 0;
        int updated = 0;
        int unchanged = 0;
        int rejected = 0;
        Set<String> seen = new HashSet<>();

        for (SisStudent s : fromSis) {
            if (isBlank(s.studentNumber()) || isBlank(s.lastName())
                    || isBlank(s.gradeLevel()) || isBlank(s.section())) {
                rejected++;
                continue;
            }
            String number = s.studentNumber().trim().toUpperCase(Locale.ROOT);
            if (!seen.add(number)) {
                rejected++; // listed twice by the SIS
                continue;
            }

            Student existing = ours.get(number);
            if (existing == null) {
                students.save(new Student(school, number, trim(s.firstName()), s.lastName().trim(),
                        s.gradeLevel().trim(), s.section().trim(), tokens.newToken()));
                created++;
            } else if (differs(existing, s)) {
                // Dirty checking: the change is written at commit, no save() needed.
                existing.update(number, trim(s.firstName()), s.lastName().trim(),
                        s.gradeLevel().trim(), s.section().trim(), s.active());
                updated++;
            } else {
                unchanged++;
            }
        }

        int notInSis = (int) ours.keySet().stream().filter(number -> !seen.contains(number)).count();
        return new SyncResult(schoolId, created, updated, unchanged, notInSis, rejected);
    }

    private static boolean differs(Student ours, SisStudent theirs) {
        return !Objects.equals(ours.getFirstName(), trim(theirs.firstName()))
                || !Objects.equals(ours.getLastName(), theirs.lastName().trim())
                || !Objects.equals(ours.getGradeLevel(), theirs.gradeLevel().trim())
                || !Objects.equals(ours.getSection(), theirs.section().trim())
                || ours.isActive() != theirs.active();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
