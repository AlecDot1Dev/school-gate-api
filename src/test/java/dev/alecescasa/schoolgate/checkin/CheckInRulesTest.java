package dev.alecescasa.schoolgate.checkin;

import dev.alecescasa.schoolgate.checkin.CheckInRules.Decision;
import dev.alecescasa.schoolgate.school.AttendanceSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests: no Spring, no database. They run in milliseconds. */
class CheckInRulesTest {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private static final AttendanceSettings SETTINGS = new AttendanceSettings(
            MANILA, LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), Duration.ofMinutes(3));

    private final CheckInRules rules = new CheckInRules();

    @ParameterizedTest(name = "{0} Manila time -> {1} {2}")
    @CsvSource({
            "07:30,    IN,  ON_TIME",
            "07:45,    IN,  ON_TIME",  // exactly at the late mark is still on time
            "07:45:59, IN,  ON_TIME",  // compared to the minute
            "07:46,    IN,  LATE",
            "11:29,    IN,  LATE",
            "11:30,    OUT, OUT",      // the out window starts here
            "16:00,    OUT, OUT",
            "05:29,    OUT, OUT",      // before the in window opens
    })
    void decidesDirectionAndOutcomeFromLocalTime(String time, Direction direction, CheckInOutcome outcome) {
        Decision decision = rules.decide(SETTINGS, at(time), null);

        assertThat(decision.direction()).isEqualTo(direction);
        assertThat(decision.outcome()).isEqualTo(outcome);
        assertThat(decision.schoolDay()).isEqualTo(DAY);
    }

    @Test
    void secondScanInsideTheRepeatWindowIsARepeat() {
        Decision decision = rules.decide(SETTINGS, at("07:32"), at("07:30"));

        assertThat(decision.outcome()).isEqualTo(CheckInOutcome.REPEAT);
    }

    @Test
    void scanAtTheEndOfTheRepeatWindowCountsAgain() {
        Decision decision = rules.decide(SETTINGS, at("07:33"), at("07:30"));

        assertThat(decision.outcome()).isEqualTo(CheckInOutcome.ON_TIME);
    }

    @Test
    void schoolDayIsTheLocalDateNotTheUtcDate() {
        // 23:30 UTC on 13 Dec is 07:30 on 14 Dec in Manila (UTC+8).
        Decision decision = rules.decide(SETTINGS, Instant.parse("2026-12-13T23:30:00Z"), null);

        assertThat(decision.schoolDay()).isEqualTo(DAY);
        assertThat(decision.outcome()).isEqualTo(CheckInOutcome.ON_TIME);
    }

    private static Instant at(String localTime) {
        return DAY.atTime(LocalTime.parse(localTime)).atZone(MANILA).toInstant();
    }
}
