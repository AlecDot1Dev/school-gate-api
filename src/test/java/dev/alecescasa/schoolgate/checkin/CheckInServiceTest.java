package dev.alecescasa.schoolgate.checkin;

import dev.alecescasa.schoolgate.attendance.AttendanceRecord;
import dev.alecescasa.schoolgate.attendance.AttendanceRecordRepository;
import dev.alecescasa.schoolgate.attendance.AttendanceStatus;
import dev.alecescasa.schoolgate.checkin.CheckInDtos.CheckInRequest;
import dev.alecescasa.schoolgate.checkin.CheckInDtos.CheckInResponse;
import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.Gate;
import dev.alecescasa.schoolgate.school.GateRepository;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckInServiceTest {

    private static final String TOKEN = "SG000000000000000000000001";
    /** 07:30 in Manila on 14 Dec 2026. */
    private static final Instant NOW = Instant.parse("2026-12-13T23:30:00Z");

    @Mock
    GateRepository gates;
    @Mock
    StudentRepository students;
    @Mock
    CheckInRepository checkIns;
    @Mock
    AttendanceRecordRepository attendance;

    CheckInService service;

    private School school;
    private Gate gate;
    private Student student;

    @BeforeEach
    void setUp() {
        // The rules are real (pure logic, nothing to fake); the clock is fixed at 07:30.
        service = new CheckInService(gates, students, checkIns, attendance, new CheckInRules(),
                Clock.fixed(NOW, ZoneOffset.UTC));

        school = new School("Test School", ZoneId.of("Asia/Manila"), LocalTime.of(5, 30),
                LocalTime.of(11, 30), LocalTime.of(7, 45), 3);
        ReflectionTestUtils.setField(school, "id", UUID.randomUUID());
        gate = new Gate(school, "Main gate");
        ReflectionTestUtils.setField(gate, "id", UUID.randomUUID());
        student = new Student(school, "S-001", "Ana", "Reyes", "Grade 4", "Sampaguita", TOKEN);
        ReflectionTestUtils.setField(student, "id", UUID.randomUUID());
    }

    @Test
    void firstArrivalSavesTheCheckInAndCreatesTheDaysAttendanceRecord() {
        UUID clientId = UUID.randomUUID();
        when(gates.findById(gate.getId())).thenReturn(Optional.of(gate));
        when(checkIns.findBySchoolIdAndClientId(school.getId(), clientId)).thenReturn(Optional.empty());
        when(students.findByTokenForUpdate(school.getId(), TOKEN)).thenReturn(Optional.of(student));
        when(checkIns.findLastCounted(student.getId(), NOW)).thenReturn(Optional.empty());
        when(checkIns.save(any(CheckIn.class))).thenAnswer(call -> call.getArgument(0));
        when(attendance.findByStudentIdAndDate(student.getId(), LocalDate.of(2026, 12, 14)))
                .thenReturn(Optional.empty());

        // Lower-case token on purpose: the service accepts it.
        CheckInResponse response = service.checkIn(
                new CheckInRequest(clientId, gate.getId(), TOKEN.toLowerCase(), null));

        assertThat(response.outcome()).isEqualTo(CheckInOutcome.ON_TIME);
        assertThat(response.replayed()).isFalse();
        assertThat(response.studentName()).isEqualTo("Ana Reyes");

        ArgumentCaptor<AttendanceRecord> saved = ArgumentCaptor.forClass(AttendanceRecord.class);
        verify(attendance).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(saved.getValue().getFirstIn()).isEqualTo(NOW);
    }

    @Test
    void aResentScanReturnsTheFirstAnswerAndSavesNothing() {
        UUID clientId = UUID.randomUUID();
        CheckIn earlier = new CheckIn(school, gate, student, clientId, Direction.IN, CheckInOutcome.ON_TIME,
                NOW, LocalDate.of(2026, 12, 14));
        when(gates.findById(gate.getId())).thenReturn(Optional.of(gate));
        when(checkIns.findBySchoolIdAndClientId(school.getId(), clientId)).thenReturn(Optional.of(earlier));

        CheckInResponse response = service.checkIn(new CheckInRequest(clientId, gate.getId(), TOKEN, null));

        assertThat(response.replayed()).isTrue();
        assertThat(response.outcome()).isEqualTo(CheckInOutcome.ON_TIME);
        verify(checkIns, never()).save(any());
        verify(attendance, never()).save(any());
    }

    @Test
    void anUnknownCardIsRejectedAndNothingIsSaved() {
        UUID clientId = UUID.randomUUID();
        when(gates.findById(gate.getId())).thenReturn(Optional.of(gate));
        when(checkIns.findBySchoolIdAndClientId(school.getId(), clientId)).thenReturn(Optional.empty());
        when(students.findByTokenForUpdate(school.getId(), TOKEN)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.checkIn(new CheckInRequest(clientId, gate.getId(), TOKEN, null)))
                .isInstanceOf(NotFoundException.class);

        verify(checkIns, never()).save(any());
        verify(attendance, never()).save(any());
    }

    @Test
    void aScanTimeFarInTheFutureIsCappedAtNowPlusFiveMinutes() {
        UUID clientId = UUID.randomUUID();
        when(gates.findById(gate.getId())).thenReturn(Optional.of(gate));
        when(checkIns.findBySchoolIdAndClientId(school.getId(), clientId)).thenReturn(Optional.empty());
        when(students.findByTokenForUpdate(school.getId(), TOKEN)).thenReturn(Optional.of(student));
        when(checkIns.findLastCounted(any(), any())).thenReturn(Optional.empty());
        when(checkIns.save(any(CheckIn.class))).thenAnswer(call -> call.getArgument(0));
        when(attendance.findByStudentIdAndDate(any(), any())).thenReturn(Optional.empty());

        CheckInResponse response = service.checkIn(
                new CheckInRequest(clientId, gate.getId(), TOKEN, NOW.plusSeconds(3600)));

        assertThat(response.scannedAt()).isEqualTo(NOW.plusSeconds(300));
    }
}
