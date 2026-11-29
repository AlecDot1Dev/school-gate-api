package dev.alecescasa.schoolgate.student

import dev.alecescasa.schoolgate.common.ConflictException
import dev.alecescasa.schoolgate.school.School
import dev.alecescasa.schoolgate.school.SchoolRepository
import dev.alecescasa.schoolgate.student.StudentDtos.CreateStudentRequest
import org.springframework.test.util.ReflectionTestUtils
import spock.lang.Specification
import spock.lang.Subject

import java.time.LocalTime
import java.time.ZoneId

/**
 * StudentService with Spock's own mocks (no Mockito). In a "then:" block,
 * "1 * students.saveAndFlush(_)" means: expect exactly one call, with any argument.
 */
class StudentServiceSpec extends Specification {

    StudentRepository students = Mock()
    SchoolRepository schools = Mock()
    QrTokenGenerator tokens = Stub() { newToken() >> 'SG000000000000000000000001' }

    @Subject
    StudentService service = new StudentService(students, schools, tokens)

    UUID schoolId = UUID.randomUUID()
    School school = new School('Test School', ZoneId.of('Asia/Manila'), LocalTime.of(5, 30),
            LocalTime.of(11, 30), LocalTime.of(7, 45), 3)

    def setup() {
        ReflectionTestUtils.setField(school, 'id', schoolId)
        schools.findById(schoolId) >> Optional.of(school)
    }

    def "a new student is saved once, with a normalized number and a fresh token"() {
        when:
        def created = service.create(request(' s-001 '))

        then:
        1 * students.existsBySchoolIdAndStudentNumber(schoolId, 'S-001') >> false
        1 * students.saveAndFlush(_ as Student) >> { Student s -> s }

        and:
        created.studentNumber() == 'S-001'
        created.qrToken() == 'SG000000000000000000000001'
    }

    def "a duplicate student number is refused and nothing is saved"() {
        given:
        students.existsBySchoolIdAndStudentNumber(schoolId, 'S-001') >> true

        when:
        service.create(request('S-001'))

        then:
        thrown(ConflictException)
        0 * students.saveAndFlush(_)
    }

    private CreateStudentRequest request(String number) {
        new CreateStudentRequest(schoolId, number, 'Ana', 'Reyes', 'Grade 4', 'Sampaguita')
    }
}
