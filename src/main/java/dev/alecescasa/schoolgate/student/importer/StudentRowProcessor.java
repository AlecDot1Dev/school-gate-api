package dev.alecescasa.schoolgate.student.importer;

import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.batch.core.scope.context.StepSynchronizationManager;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Turns a CSV row into a new Student, or returns null to <b>filter</b> it out (Spring Batch then
 * counts it in filterCount and doesn't write it). Rows are filtered when they are invalid, when
 * the student number already exists, or when it appears twice in the same file.
 *
 * <p>Created fresh for every job run (step scope), so the "seen" set never leaks between imports.
 */
public class StudentRowProcessor implements ItemProcessor<StudentCsvRow, Student> {

    static final String SKIPPED_KEY = "skipped";
    private static final int MAX_NOTES = 50;

    private final School school;
    private final StudentRepository students;
    private final QrTokenGenerator tokens;
    private final Validator validator;
    private final Set<String> seen = new HashSet<>();
    private final List<String> notes = new ArrayList<>();

    public StudentRowProcessor(School school, StudentRepository students, QrTokenGenerator tokens, Validator validator) {
        this.school = school;
        this.students = students;
        this.tokens = tokens;
        this.validator = validator;
    }

    @Override
    public Student process(StudentCsvRow row) {
        Set<ConstraintViolation<StudentCsvRow>> violations = validator.validate(row);
        if (!violations.isEmpty()) {
            String problems = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            return skip(row, problems);
        }

        String number = row.studentNumber().trim().toUpperCase(Locale.ROOT);
        if (!seen.add(number)) {
            return skip(row, "appears twice in the file");
        }
        if (students.existsBySchoolIdAndStudentNumber(school.getId(), number)) {
            return skip(row, "already exists");
        }

        return new Student(school, number, trim(row.firstName()), row.lastName().trim(),
                row.gradeLevel().trim(), row.section().trim(), tokens.newToken());
    }

    /** Remembers why, in the step's execution context, so the API can report it. */
    private Student skip(StudentCsvRow row, String reason) {
        if (notes.size() < MAX_NOTES) {
            notes.add((row.studentNumber() == null ? "(no number)" : row.studentNumber().trim()) + ": " + reason);
            var context = StepSynchronizationManager.getContext();
            if (context != null) {
                context.getStepExecution().getExecutionContext().put(SKIPPED_KEY, new ArrayList<>(notes));
            }
        }
        return null;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
