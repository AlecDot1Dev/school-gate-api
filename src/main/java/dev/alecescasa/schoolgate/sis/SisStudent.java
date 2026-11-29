package dev.alecescasa.schoolgate.sis;

/** A student as the outside system describes them (its JSON shape, not ours). */
public record SisStudent(String studentNumber, String firstName, String lastName,
                         String gradeLevel, String section, boolean active) {
}
