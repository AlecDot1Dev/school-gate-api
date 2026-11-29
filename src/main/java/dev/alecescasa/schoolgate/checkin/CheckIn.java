package dev.alecescasa.schoolgate.checkin;

import dev.alecescasa.schoolgate.school.Gate;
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
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One scan of a student's ID card at a gate. Never changed after it is written. */
@Entity
@Table(name = "check_ins")
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "school_id", updatable = false)
    private School school;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gate_id", updatable = false)
    private Gate gate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", updatable = false)
    private Student student;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    // STRING stores the enum's name ("IN"), not its position (0), so reordering the enum is safe.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, updatable = false)
    private Direction direction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private CheckInOutcome outcome;

    @Column(name = "scanned_at", nullable = false, updatable = false)
    private Instant scannedAt;

    @Column(name = "local_date", nullable = false, updatable = false)
    private LocalDate localDate;

    @CreationTimestamp
    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected CheckIn() {
    }

    public CheckIn(School school, Gate gate, Student student, UUID clientId, Direction direction,
                   CheckInOutcome outcome, Instant scannedAt, LocalDate localDate) {
        this.school = school;
        this.gate = gate;
        this.student = student;
        this.clientId = clientId;
        this.direction = direction;
        this.outcome = outcome;
        this.scannedAt = scannedAt;
        this.localDate = localDate;
    }

    public UUID getId() {
        return id;
    }

    public Gate getGate() {
        return gate;
    }

    public Student getStudent() {
        return student;
    }

    public UUID getClientId() {
        return clientId;
    }

    public Direction getDirection() {
        return direction;
    }

    public CheckInOutcome getOutcome() {
        return outcome;
    }

    public Instant getScannedAt() {
        return scannedAt;
    }

    public LocalDate getLocalDate() {
        return localDate;
    }
}
