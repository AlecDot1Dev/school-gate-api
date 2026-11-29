package dev.alecescasa.schoolgate.attendance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    Optional<AttendanceRecord> findByStudentIdAndDate(UUID studentId, LocalDate date);

    List<AttendanceRecord> findBySchoolIdAndDate(UUID schoolId, LocalDate date);
}
