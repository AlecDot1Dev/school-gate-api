package dev.alecescasa.schoolgate.student;

import dev.alecescasa.schoolgate.audit.AuditDescribable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/**
 * The JSON shapes of the student API, as records (DTOs, data transfer objects).
 * Entities never leave the service layer: the API can change without changing the database,
 * and the other way round.
 */
public final class StudentDtos {

    private StudentDtos() {
    }

    /** POST /api/students. The annotations are checked by @Valid in the controller. */
    public record CreateStudentRequest(
            @NotNull UUID schoolId,
            @NotBlank @Size(max = 40) String studentNumber,
            @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Size(max = 40) String gradeLevel,
            @NotBlank @Size(max = 60) String section) {
    }

    /** PUT /api/students/{id}. The school and the QR token can't be changed. */
    public record UpdateStudentRequest(
            @NotBlank @Size(max = 40) String studentNumber,
            @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Size(max = 40) String gradeLevel,
            @NotBlank @Size(max = 60) String section,
            boolean active) {
    }

    public record StudentResponse(
            UUID id,
            UUID schoolId,
            String studentNumber,
            String firstName,
            String lastName,
            String gradeLevel,
            String section,
            String qrToken,
            boolean active,
            Instant createdAt,
            Instant updatedAt) implements AuditDescribable {

        public static StudentResponse from(Student s) {
            return new StudentResponse(s.getId(), s.getSchool().getId(), s.getStudentNumber(),
                    s.getFirstName(), s.getLastName(), s.getGradeLevel(), s.getSection(),
                    s.getQrToken(), s.isActive(), s.getCreatedAt(), s.getUpdatedAt());
        }

        @Override
        public Object auditId() {
            return id;
        }
    }
}
