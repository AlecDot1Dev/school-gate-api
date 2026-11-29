package dev.alecescasa.schoolgate.checkin;

import dev.alecescasa.schoolgate.school.AttendanceSettings;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Decides what a scan means. Pure logic: no database, no Spring calls, no clock. It only uses
 * its inputs, which makes it easy to unit-test.
 *
 * <p>Ported from School Gate's Postgres function record_scans, where these rules lived in SQL.
 */
@Component
public class CheckInRules {

    /** The direction and outcome of one scan, and the school day it belongs to. */
    public record Decision(Direction direction, CheckInOutcome outcome, LocalDate schoolDay) {
    }

    /**
     * @param settings        the school's attendance settings
     * @param scannedAt       when the card was scanned
     * @param lastCountedScan the student's previous scan that counted, or null if none
     */
    public Decision decide(AttendanceSettings settings, Instant scannedAt, Instant lastCountedScan) {
        // Rules are in the school's local time, to the minute (07:45:59 is still 07:45).
        ZonedDateTime local = scannedAt.atZone(settings.zone()).truncatedTo(ChronoUnit.MINUTES);
        LocalTime time = local.toLocalTime();

        boolean inWindow = !time.isBefore(settings.inFrom()) && time.isBefore(settings.outFrom());
        Direction direction = inWindow ? Direction.IN : Direction.OUT;

        CheckInOutcome outcome;
        if (isRepeat(scannedAt, lastCountedScan, settings.repeatWindow())) {
            outcome = CheckInOutcome.REPEAT;
        } else if (direction == Direction.OUT) {
            outcome = CheckInOutcome.OUT;
        } else if (time.isAfter(settings.lateAfter())) {
            outcome = CheckInOutcome.LATE;
        } else {
            outcome = CheckInOutcome.ON_TIME;
        }
        return new Decision(direction, outcome, local.toLocalDate());
    }

    /** A second scan within the window (e.g. the guard scanned twice) doesn't count again. */
    private static boolean isRepeat(Instant scannedAt, Instant lastCountedScan, Duration window) {
        return lastCountedScan != null
                && Duration.between(lastCountedScan, scannedAt).compareTo(window) < 0;
    }
}
