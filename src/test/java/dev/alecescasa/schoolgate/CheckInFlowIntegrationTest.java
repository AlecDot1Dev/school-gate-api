package dev.alecescasa.schoolgate;

import com.jayway.jsonpath.JsonPath;
import dev.alecescasa.schoolgate.audit.AuditEntryRepository;
import dev.alecescasa.schoolgate.school.Gate;
import dev.alecescasa.schoolgate.school.GateRepository;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End to end through the real stack: HTTP -> controllers -> services -> JPA -> PostgreSQL 17
 * running in Docker (Testcontainers). Nothing is mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CheckInFlowIntegrationTest {

    // A signed-in admin / guard, without going through the login endpoint (see AuthIntegrationTest for that).
    static final JwtRequestPostProcessor ADMIN = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    static final JwtRequestPostProcessor GUARD = jwt().authorities(new SimpleGrantedAuthority("ROLE_GUARD"));

    // Monday 23 Nov 2026 in Manila (UTC+8). In the past, so no scan is capped as "future".
    private static final String DAY = "2026-11-23";
    private static final String AT_0730_MANILA = "2026-11-22T23:30:00Z";
    private static final String AT_0731_MANILA = "2026-11-22T23:31:00Z";
    private static final String AT_1600_MANILA = "2026-11-23T08:00:00Z";

    @Autowired
    MockMvc mvc;
    @Autowired
    SchoolRepository schools;
    @Autowired
    GateRepository gates;
    @Autowired
    AuditEntryRepository auditLog;

    private School school;
    private Gate gate;

    @BeforeEach
    void setUp() {
        // A fresh school per test, so tests don't see each other's data.
        school = schools.save(new School("Test School " + UUID.randomUUID(), ZoneId.of("Asia/Manila"),
                LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), 3));
        gate = gates.save(new Gate(school, "Main gate"));
    }

    @Test
    void aStudentIsCreatedScannedInAndOutAndShowsAsPresent() throws Exception {
        String created = mvc.perform(post("/api/students").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"schoolId": "%s", "studentNumber": "s-001", "firstName": "Ana",
                                 "lastName": "Reyes", "gradeLevel": "Grade 4", "section": "Sampaguita"}
                                """.formatted(school.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", notNullValue()))
                .andExpect(jsonPath("$.studentNumber").value("S-001"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(created, "$.qrToken");

        // Arrival at 07:30: on time.
        UUID firstScan = UUID.randomUUID();
        String arrival = scan(firstScan, token, AT_0730_MANILA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("ON_TIME"))
                .andExpect(jsonPath("$.studentName").value("Ana Reyes"))
                .andReturn().getResponse().getContentAsString();
        String checkInId = JsonPath.read(arrival, "$.id");

        // The phone lost its connection and sent the same scan again: same answer, 200 not 201.
        scan(firstScan, token, AT_0730_MANILA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(checkInId))
                .andExpect(jsonPath("$.replayed").value(true));

        // The guard scanned twice: a repeat.
        scan(UUID.randomUUID(), token, AT_0731_MANILA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("REPEAT"));

        // Going home at 16:00.
        scan(UUID.randomUUID(), token, AT_1600_MANILA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("OUT"));

        mvc.perform(get("/api/attendance").with(ADMIN).param("schoolId", school.getId().toString()).param("date", DAY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.present").value(1))
                .andExpect(jsonPath("$.totals.absent").value(0))
                .andExpect(jsonPath("$.students[0].status").value("PRESENT"))
                .andExpect(jsonPath("$.students[0].firstIn").value("2026-11-22T23:30:00Z"))
                .andExpect(jsonPath("$.students[0].lastOut").value("2026-11-23T08:00:00Z"));

        // The audit aspect logged the check-in, in the same transaction.
        assertThat(auditLog.findAll())
                .anySatisfy(entry -> {
                    assertThat(entry.getAction()).isEqualTo("CHECK_IN");
                    assertThat(entry.getEntityId()).isEqualTo(checkInId);
                });
    }

    @Test
    void aStudentWithNoScanIsAbsent() throws Exception {
        mvc.perform(post("/api/students").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"schoolId": "%s", "studentNumber": "S-002", "firstName": "Ben",
                                 "lastName": "Cruz", "gradeLevel": "Grade 5", "section": "Rizal"}
                                """.formatted(school.getId())))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/attendance").with(ADMIN).param("schoolId", school.getId().toString()).param("date", DAY))
                .andExpect(jsonPath("$.totals.absent").value(1))
                .andExpect(jsonPath("$.students[0].status").value("ABSENT"));
    }

    @Test
    void anUnknownCardGets404() throws Exception {
        scan(UUID.randomUUID(), "SG0000000000000000000000ZZ", AT_0730_MANILA)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Unknown or inactive ID card"));
    }

    @Test
    void aDuplicateStudentNumberGets409() throws Exception {
        String body = """
                {"schoolId": "%s", "studentNumber": "S-003", "lastName": "Santos",
                 "gradeLevel": "Grade 6", "section": "Mabini"}
                """.formatted(school.getId());
        mvc.perform(post("/api/students").with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/students").with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    private ResultActions scan(UUID clientId, String token, String scannedAt) throws Exception {
        return mvc.perform(post("/api/check-ins").with(GUARD)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"clientId": "%s", "gateId": "%s", "token": "%s", "scannedAt": "%s"}
                        """.formatted(clientId, gate.getId(), token, scannedAt)));
    }
}
