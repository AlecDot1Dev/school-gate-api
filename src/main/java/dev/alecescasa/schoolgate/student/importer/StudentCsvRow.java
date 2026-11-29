package dev.alecescasa.schoolgate.student.importer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * One line of the import file, as read. The CSV header must be:
 * {@code student_number,first_name,last_name,grade_level,section}
 */
public record StudentCsvRow(
        @NotBlank @Size(max = 40) String studentNumber,
        @Size(max = 80) String firstName,
        @NotBlank @Size(max = 80) String lastName,
        @NotBlank @Size(max = 40) String gradeLevel,
        @NotBlank @Size(max = 60) String section) {

    static final String[] COLUMNS = {"studentNumber", "firstName", "lastName", "gradeLevel", "section"};
}
