package dev.alecescasa.schoolgate.student;

import dev.alecescasa.schoolgate.audit.Audited;
import dev.alecescasa.schoolgate.common.ConflictException;
import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.StudentDtos.CreateStudentRequest;
import dev.alecescasa.schoolgate.student.StudentDtos.StudentResponse;
import dev.alecescasa.schoolgate.student.StudentDtos.UpdateStudentRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Business rules for students. Dependencies arrive through the constructor (dependency
 * injection): this class never calls "new" on a repository, and a test can pass in mocks.
 *
 * <p>readOnly = true at class level: reads skip dirty checking and can go to a read replica.
 * Methods that write override it with a plain @Transactional.
 */
@Service
@Transactional(readOnly = true)
public class StudentService {

    private final StudentRepository students;
    private final SchoolRepository schools;
    private final QrTokenGenerator tokens;

    public StudentService(StudentRepository students, SchoolRepository schools, QrTokenGenerator tokens) {
        this.students = students;
        this.schools = schools;
        this.tokens = tokens;
    }

    public List<StudentResponse> list(UUID schoolId) {
        return students.findBySchoolIdOrderByLastNameAscFirstNameAsc(schoolId).stream()
                .map(StudentResponse::from)
                .toList();
    }

    public StudentResponse get(UUID id) {
        return StudentResponse.from(find(id));
    }

    @Transactional
    @Audited(action = "CREATE", entity = "student")
    public StudentResponse create(CreateStudentRequest request) {
        School school = schools.findById(request.schoolId())
                .orElseThrow(() -> new NotFoundException("School not found: " + request.schoolId()));
        String number = normalizeNumber(request.studentNumber());
        if (students.existsBySchoolIdAndStudentNumber(school.getId(), number)) {
            throw new ConflictException("Student number already exists: " + number);
        }

        Student student = new Student(school, number, trim(request.firstName()), request.lastName().trim(),
                request.gradeLevel().trim(), request.section().trim(), tokens.newToken());
        // saveAndFlush: write now, so the database fills in created_at/updated_at for the response.
        return StudentResponse.from(students.saveAndFlush(student));
    }

    @Transactional
    @Audited(action = "UPDATE", entity = "student")
    public StudentResponse update(UUID id, UpdateStudentRequest request) {
        Student student = find(id);
        String number = normalizeNumber(request.studentNumber());
        if (!number.equals(student.getStudentNumber())
                && students.existsBySchoolIdAndStudentNumber(student.getSchool().getId(), number)) {
            throw new ConflictException("Student number already exists: " + number);
        }

        // No save() call needed: the entity is "managed", so JPA writes the changes at commit
        // (dirty checking). saveAndFlush only makes the new updated_at visible in the response.
        student.update(number, trim(request.firstName()), request.lastName().trim(),
                request.gradeLevel().trim(), request.section().trim(), request.active());
        return StudentResponse.from(students.saveAndFlush(student));
    }

    @Transactional
    @Audited(action = "DEACTIVATE", entity = "student")
    public void deactivate(UUID id) {
        find(id).deactivate();
    }

    private Student find(UUID id) {
        return students.findById(id).orElseThrow(() -> new NotFoundException("Student not found: " + id));
    }

    /** Student numbers are compared case-insensitively: "s-001" and "S-001" are the same student. */
    private static String normalizeNumber(String number) {
        return number.trim().toUpperCase(Locale.ROOT);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
