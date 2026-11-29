package dev.alecescasa.schoolgate.attendance;

import dev.alecescasa.schoolgate.school.School;
import dev.alecescasa.schoolgate.student.Student;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A student's attendance for one school day: when they first arrived and last left. */
@Entity
@Table(name = "attendance_records")
public class AttendanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "school_id", updatable = false)
    private School school;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", updatable = false)
    private Student student;

    @Column(nullable = false, updatable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AttendanceStatus status;

    @Column(name = "first_in", nullable = false)
    private Instant firstIn;

    @Column(name = "last_out")
    private Instant lastOut;

    @Version
    private long version;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AttendanceRecord() {
    }

    public AttendanceRecord(School school, Student student, LocalDate date,
                            AttendanceStatus status, Instant firstIn) {
        if (status == AttendanceStatus.ABSENT) {
            throw new IllegalArgumentException("ABSENT is never stored");
        }
        this.school = school;
        this.student = student;
        this.date = date;
        this.status = status;
        this.firstIn = firstIn;
    }

    /** An arrival scan. Only an earlier one changes the record (scans can sync late from offline phones). */
    public void recordArrival(Instant at, AttendanceStatus statusAtThatTime) {
        if (at.isBefore(firstIn)) {
            firstIn = at;
            status = statusAtThatTime;
        }
    }

    /** A departure scan. Keeps the latest one. */
    public void recordDeparture(Instant at) {
        if (lastOut == null || at.isAfter(lastOut)) {
            lastOut = at;
        }
    }

    public UUID getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public LocalDate getDate() {
        return date;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public Instant getFirstIn() {
        return firstIn;
    }

    public Instant getLastOut() {
        return lastOut;
    }
}
