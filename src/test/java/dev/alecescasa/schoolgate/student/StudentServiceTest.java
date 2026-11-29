package dev.alecescasa.schoolgate.student;

import dev.alecescasa.schoolgate.common.ConflictException;
import dev.alecescasa.schoolgate.common.NotFoundException;
import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.school.SchoolRepository;
import dev.alecescasa.schoolgate.student.StudentDtos.CreateStudentRequest;
import dev.alecescasa.schoolgate.student.StudentDtos.StudentResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests with Mockito: the repositories are fakes ("mocks"), so these tests check only the
 * service's own rules. This works because of constructor injection: @InjectMocks passes the
 * mocks to StudentService's constructor, and no Spring container is started.
 */
@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    StudentRepository students;
    @Mock
    SchoolRepository schools;
    @Mock
    QrTokenGenerator tokens;

    @InjectMocks
    StudentService service;

    private final UUID schoolId = UUID.randomUUID();
    private School school;

    @BeforeEach
    void setUp() {
        school = new School("Test School", ZoneId.of("Asia/Manila"), LocalTime.of(5, 30),
                LocalTime.of(11, 30), LocalTime.of(7, 45), 3);
        ReflectionTestUtils.setField(school, "id", schoolId); // normally set by the database
    }

    @Test
    void createNormalizesTheNumberAndGivesTheStudentANewToken() {
        when(schools.findById(schoolId)).thenReturn(Optional.of(school));
        when(students.existsBySchoolIdAndStudentNumber(schoolId, "S-001")).thenReturn(false);
        when(tokens.newToken()).thenReturn("SG000000000000000000000001");
        when(students.saveAndFlush(any(Student.class))).thenAnswer(call -> call.getArgument(0));

        StudentResponse created = service.create(
                new CreateStudentRequest(schoolId, " s-001 ", "Ana", "Reyes", "Grade 4", "Sampaguita"));

        assertThat(created.studentNumber()).isEqualTo("S-001");
        assertThat(created.qrToken()).isEqualTo("SG000000000000000000000001");
        assertThat(created.active()).isTrue();
    }

    @Test
    void createRejectsADuplicateStudentNumber() {
        when(schools.findById(schoolId)).thenReturn(Optional.of(school));
        when(students.existsBySchoolIdAndStudentNumber(schoolId, "S-001")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new CreateStudentRequest(schoolId, "S-001", "Ana", "Reyes", "Grade 4", "Sampaguita")))
                .isInstanceOf(ConflictException.class);

        verify(students, never()).saveAndFlush(any());
    }

    @Test
    void createFailsForAnUnknownSchool() {
        when(schools.findById(schoolId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(
                new CreateStudentRequest(schoolId, "S-001", "Ana", "Reyes", "Grade 4", "Sampaguita")))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getFailsForAnUnknownStudent() {
        UUID id = UUID.randomUUID();
        when(students.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(id.toString());
    }
}
