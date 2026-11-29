package dev.alecescasa.schoolgate;

import dev.alecescasa.schoolgate.attendance.AttendanceRecordRepository;
import dev.alecescasa.schoolgate.audit.AuditLogWriter;
import dev.alecescasa.schoolgate.checkin.CheckInRepository;
import dev.alecescasa.schoolgate.school.Gate;
import dev.alecescasa.schoolgate.school.GateRepository;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves the check-in never half-saves. The audit write is the LAST step of the transaction;
 * we make it fail, and then check that the check-in and attendance rows written before it were
 * rolled back too.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CheckInRollbackIntegrationTest {

    // A signed-in admin / guard, without going through the login endpoint (see AuthIntegrationTest for that).
    static final JwtRequestPostProcessor ADMIN = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    static final JwtRequestPostProcessor GUARD = jwt().authorities(new SimpleGrantedAuthority("ROLE_GUARD"));

    @Autowired
    MockMvc mvc;
    @Autowired
    SchoolRepository schools;
    @Autowired
    GateRepository gates;
    @Autowired
    StudentRepository students;
    @Autowired
    CheckInRepository checkIns;
    @Autowired
    AttendanceRecordRepository attendance;
    @Autowired
    QrTokenGenerator tokens;

    // Replaces the real audit writer in this test's Spring context.
    @MockitoBean
    AuditLogWriter auditWriter;

    @Test
    void whenTheAuditWriteFailsNothingFromTheCheckInIsSaved() throws Exception {
        School school = schools.save(new School("Rollback School " + UUID.randomUUID(), ZoneId.of("Asia/Manila"),
                LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), 3));
        Gate gate = gates.save(new Gate(school, "Main gate"));
        Student student = students.save(new Student(school, "S-100", "Carla", "Dizon", "Grade 3", "Luna",
                tokens.newToken()));

        doThrow(new IllegalStateException("audit store is down"))
                .when(auditWriter).write(any(), any(), any(), any());

        mvc.perform(post("/api/check-ins").with(GUARD)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientId": "%s", "gateId": "%s", "token": "%s", "scannedAt": "2026-11-22T23:30:00Z"}
                                """.formatted(UUID.randomUUID(), gate.getId(), student.getQrToken())))
                .andExpect(status().isInternalServerError());

        assertThat(checkIns.findLastCounted(student.getId(), Instant.now())).isEmpty();
        assertThat(attendance.findByStudentIdAndDate(student.getId(), LocalDate.of(2026, 11, 23))).isEmpty();
    }
}
