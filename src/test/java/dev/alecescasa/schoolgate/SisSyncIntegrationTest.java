package dev.alecescasa.schoolgate;

import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.sis.SisClient;
import dev.alecescasa.schoolgate.sis.SisStudent;
import dev.alecescasa.schoolgate.sis.SisUnavailableException;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The sync's database side, with the outside system replaced by a mock. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SisSyncIntegrationTest {

    static final JwtRequestPostProcessor ADMIN = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));

    @Autowired
    MockMvc mvc;
    @Autowired
    SchoolRepository schools;
    @Autowired
    StudentRepository students;
    @Autowired
    QrTokenGenerator tokens;

    @MockitoBean
    SisClient sisClient;

    private School school;

    @BeforeEach
    void setUp() {
        school = schools.save(new School("SIS School " + UUID.randomUUID(), ZoneId.of("Asia/Manila"),
                LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), 3));
        students.save(new Student(school, "S-1", "Ana", "Reyes", "Grade 4", "Sampaguita", tokens.newToken()));
        students.save(new Student(school, "S-2", "Ben", "Cruz", "Grade 4", "Sampaguita", tokens.newToken()));
        students.save(new Student(school, "S-9", "Old", "Record", "Grade 6", "Mabini", tokens.newToken()));
    }

    @Test
    void createsNewStudentsUpdatesChangedOnesAndReportsTheRest() throws Exception {
        when(sisClient.fetchStudents(anyString())).thenReturn(List.of(
                new SisStudent("S-1", "Ana", "Reyes", "Grade 4", "Rosal", true),      // moved section
                new SisStudent("S-2", "Ben", "Cruz", "Grade 4", "Sampaguita", true),  // same
                new SisStudent("s-3", "Carla", "Dizon", "Grade 5", "Rizal", true),    // new
                new SisStudent("", "No", "Number", "Grade 5", "Rizal", true)));       // unusable

        mvc.perform(post("/api/schools/{id}/sis-sync", school.getId()).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.updated").value(1))
                .andExpect(jsonPath("$.unchanged").value(1))
                .andExpect(jsonPath("$.notInSis").value(1))
                .andExpect(jsonPath("$.rejected").value(1));

        List<Student> after = students.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId());
        assertThat(after).extracting(Student::getStudentNumber).contains("S-3");
        assertThat(after).filteredOn(s -> s.getStudentNumber().equals("S-1"))
                .extracting(Student::getSection).containsExactly("Rosal");

        // Running it again changes nothing.
        mvc.perform(post("/api/schools/{id}/sis-sync", school.getId()).with(ADMIN))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.updated").value(0))
                .andExpect(jsonPath("$.unchanged").value(3));
    }

    @Test
    void anUnavailableSisGives503AndChangesNothing() throws Exception {
        when(sisClient.fetchStudents(anyString())).thenThrow(new SisUnavailableException("down", null));

        mvc.perform(post("/api/schools/{id}/sis-sync", school.getId()).with(ADMIN))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("School information system unavailable"));

        assertThat(students.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId())).hasSize(3);
    }
}
