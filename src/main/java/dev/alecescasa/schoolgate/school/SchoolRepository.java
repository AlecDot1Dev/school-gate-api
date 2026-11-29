package dev.alecescasa.schoolgate.school;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Spring Data writes the implementation: save, findById, findAll, delete and more. */
public interface SchoolRepository extends JpaRepository<School, UUID> {
}
