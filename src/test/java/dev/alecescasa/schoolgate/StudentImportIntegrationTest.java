package dev.alecescasa.schoolgate;

import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.QrTokenGenerator;
import dev.alecescasa.schoolgate.student.Student;
import dev.alecescasa.schoolgate.student.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The Spring Batch CSV import, end to end against PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StudentImportIntegrationTest {

    static final JwtRequestPostProcessor ADMIN = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    static final JwtRequestPostProcessor GUARD = jwt().authorities(new SimpleGrantedAuthority("ROLE_GUARD"));

    @Autowired
    MockMvc mvc;
    @Autowired
    SchoolRepository schools;
    @Autowired
    StudentRepository students;
    @Autowired
    QrTokenGenerator tokens;

    private School school;

    @BeforeEach
    void setUp() {
        school = schools.save(new School("Import School " + UUID.randomUUID(), ZoneId.of("Asia/Manila"),
                LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), 3));
        students.save(new Student(school, "S-EXIST", "Old", "Student", "Grade 6", "Mabini", tokens.newToken()));
    }

    @Test
    void validRowsAreImportedAndBadOnesAreSkippedWithAReason() throws Exception {
        String csv = """
                student_number,first_name,last_name,grade_level,section
                S-101,Ana,Reyes,Grade 4,Sampaguita
                S-102,Ben,Cruz,Grade 4,Sampaguita
                S-103,,Dizon,Grade 5,Rizal
                S-104,Dan,,Grade 5,Rizal
                s-101,Dup,Row,Grade 4,Sampaguita
                S-EXIST,Again,Student,Grade 6,Mabini
                """;

        upload(csv)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.read").value(6))
                .andExpect(jsonPath("$.imported").value(3))
                .andExpect(jsonPath("$.skipped").value(3))
                .andExpect(jsonPath("$.notes").value(hasItem("S-104: lastName must not be blank")))
                .andExpect(jsonPath("$.notes").value(hasItem("s-101: appears twice in the file")))
                .andExpect(jsonPath("$.notes").value(hasItem("S-EXIST: already exists")));

        assertThat(students.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()))
                .extracting(Student::getStudentNumber)
                .containsExactlyInAnyOrder("S-EXIST", "S-101", "S-102", "S-103");
    }

    @Test
    void aBrokenLineFailsTheJobWithASafeMessage() throws Exception {
        String csv = """
                student_number,first_name,last_name,grade_level,section
                S-201,Ana,Reyes,Grade 4,Sampaguita
                S-202,too,many,columns,here,oops
                """;

        upload(csv)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.error").value(containsString("Line 3 could not be read")))
                .andExpect(jsonPath("$.error").value(not(containsString("student-import-")))); // no server paths
    }

    @Test
    void guardsCannotImport() throws Exception {
        mvc.perform(multipart("/api/students/import").file(csvFile("student_number\n"))
                        .param("schoolId", school.getId().toString()).with(GUARD))
                .andExpect(status().isForbidden());
    }

    private ResultActions upload(String csv) throws Exception {
        return mvc.perform(multipart("/api/students/import").file(csvFile(csv))
                .param("schoolId", school.getId().toString()).with(ADMIN));
    }

    private static MockMultipartFile csvFile(String csv) {
        return new MockMultipartFile("file", "students.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }
}
