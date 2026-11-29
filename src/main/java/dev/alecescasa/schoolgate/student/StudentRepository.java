package dev.alecescasa.schoolgate.student;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentRepository extends JpaRepository<Student, UUID> {

    // "Derived queries": Spring Data builds the SQL from the method name.
    List<Student> findBySchoolIdOrderByLastNameAscFirstNameAsc(UUID schoolId);

    List<Student> findBySchoolIdAndActiveTrueOrderByLastNameAscFirstNameAsc(UUID schoolId);

    boolean existsBySchoolIdAndStudentNumber(UUID schoolId, String studentNumber);

    /**
     * Finds a card's student and locks the row (SELECT ... FOR UPDATE) until the transaction ends,
     * so two gates scanning the same card at the same moment are handled one after the other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s where s.school.id = :schoolId and s.qrToken = :token")
    Optional<Student> findByTokenForUpdate(UUID schoolId, String token);
}
