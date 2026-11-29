package dev.alecescasa.schoolgate.school;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

/** A school, with the attendance settings its gates use. */
@Entity
@Table(name = "schools")
public class School {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 60)
    private String timezone;

    @Column(name = "in_from", nullable = false)
    private LocalTime inFrom;

    @Column(name = "out_from", nullable = false)
    private LocalTime outFrom;

    @Column(name = "late_after", nullable = false)
    private LocalTime lateAfter;

    @Column(name = "repeat_window_minutes", nullable = false)
    private int repeatWindowMinutes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA, which creates objects through a no-argument constructor. */
    protected School() {
    }

    public School(String name, ZoneId timezone, LocalTime inFrom, LocalTime outFrom,
                  LocalTime lateAfter, int repeatWindowMinutes) {
        this.name = name;
        this.timezone = timezone.getId();
        this.inFrom = inFrom;
        this.outFrom = outFrom;
        this.lateAfter = lateAfter;
        this.repeatWindowMinutes = repeatWindowMinutes;
    }

    /** The settings the check-in rules need, as one immutable value. */
    public AttendanceSettings settings() {
        return new AttendanceSettings(ZoneId.of(timezone), inFrom, outFrom, lateAfter,
                Duration.ofMinutes(repeatWindowMinutes));
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
