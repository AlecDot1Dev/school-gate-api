package dev.alecescasa.schoolgate.student;

import dev.alecescasa.schoolgate.school.School;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * A student and their ID card token. Fields are private and change only through methods
 * (encapsulation), so a student can't end up half-updated.
 */
@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "school_id")
    private School school;

    @Column(name = "student_number", nullable = false, length = 40)
    private String studentNumber;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(name = "grade_level", nullable = false, length = 40)
    private String gradeLevel;

    @Column(nullable = false, length = 60)
    private String section;

    @Column(name = "qr_token", nullable = false, length = 26, unique = true, updatable = false)
    private String qrToken;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Optimistic locking: if two requests edit the same student, the second one fails
    // instead of silently overwriting the first.
    @Version
    private long version;

    protected Student() {
    }

    public Student(School school, String studentNumber, String firstName, String lastName,
                   String gradeLevel, String section, String qrToken) {
        this.school = school;
        this.studentNumber = studentNumber;
        this.firstName = firstName;
        this.lastName = lastName;
        this.gradeLevel = gradeLevel;
        this.section = section;
        this.qrToken = qrToken;
    }

    public void update(String studentNumber, String firstName, String lastName,
                       String gradeLevel, String section, boolean active) {
        this.studentNumber = studentNumber;
        this.firstName = firstName;
        this.lastName = lastName;
        this.gradeLevel = gradeLevel;
        this.section = section;
        this.active = active;
    }

    /** Students are deactivated, not deleted, so their attendance history stays intact. */
    public void deactivate() {
        this.active = false;
    }

    public String fullName() {
        return (firstName + " " + lastName).trim();
    }

    public UUID getId() {
        return id;
    }

    public School getSchool() {
        return school;
    }

    public String getStudentNumber() {
        return studentNumber;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getGradeLevel() {
        return gradeLevel;
    }

    public String getSection() {
        return section;
    }

    public String getQrToken() {
        return qrToken;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
