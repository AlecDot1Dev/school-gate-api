package dev.alecescasa.schoolgate.checkin;

import dev.alecescasa.schoolgate.audit.AuditDescribable;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class CheckInDtos {

    private CheckInDtos() {
    }

    /**
     * POST /api/check-ins: one scan from a gate device.
     *
     * @param clientId  made by the device for each scan; sending the same one again is safe
     * @param gateId    which gate scanned
     * @param token     the text in the ID card's QR code
     * @param scannedAt when the device scanned it (optional: defaults to now; may be earlier
     *                  if the device was offline)
     */
    public record CheckInRequest(
            @NotNull UUID clientId,
            @NotNull UUID gateId,
            @NotBlank @Pattern(regexp = QrTokenGenerator.PATTERN, flags = Pattern.Flag.CASE_INSENSITIVE,
                    message = "is not a valid ID card code") String token,
            Instant scannedAt) {
    }

    /** What the gate screen shows after a scan. */
    public record CheckInResponse(
            UUID id,
            UUID clientId,
            CheckInOutcome outcome,
            Direction direction,
            Instant scannedAt,
            LocalDate schoolDay,
            UUID studentId,
            String studentName,
            String gradeLevel,
            String section,
            boolean replayed) implements AuditDescribable {

        static CheckInResponse from(CheckIn checkIn, boolean replayed) {
            Student s = checkIn.getStudent();
            return new CheckInResponse(checkIn.getId(), checkIn.getClientId(), checkIn.getOutcome(),
                    checkIn.getDirection(), checkIn.getScannedAt(), checkIn.getLocalDate(), s.getId(),
                    s.fullName(), s.getGradeLevel(), s.getSection(), replayed);
        }

        @Override
        public Object auditId() {
            return id;
        }

        @Override
        public String auditDetails() {
            return outcome + (replayed ? " (replayed)" : "");
        }
    }
}
