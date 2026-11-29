package dev.alecescasa.schoolgate.checkin

import dev.alecescasa.schoolgate.school.AttendanceSettings
import spock.lang.Specification
import spock.lang.Subject

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The same rules as CheckInRulesTest, written as a Spock specification in Groovy.
 * given / when / then blocks read like the business rule, and the "where:" table runs the
 * feature once per row, with each row named in the report.
 */
class CheckInRulesSpec extends Specification {

    static final ZoneId MANILA = ZoneId.of('Asia/Manila')
    static final LocalDate DAY = LocalDate.of(2026, 12, 14)
    static final AttendanceSettings SETTINGS = new AttendanceSettings(
            MANILA, LocalTime.of(5, 30), LocalTime.of(11, 30), LocalTime.of(7, 45), Duration.ofMinutes(3))

    @Subject
    CheckInRules rules = new CheckInRules()

    def "a scan at #time Manila time is #direction / #outcome"() {
        when:
        def decision = rules.decide(SETTINGS, at(time), null)

        then:
        decision.direction() == direction
        decision.outcome() == outcome
        decision.schoolDay() == DAY

        where:
        time       || direction     | outcome
        '05:29'    || Direction.OUT | CheckInOutcome.OUT
        '07:30'    || Direction.IN  | CheckInOutcome.ON_TIME
        '07:45'    || Direction.IN  | CheckInOutcome.ON_TIME
        '07:45:59' || Direction.IN  | CheckInOutcome.ON_TIME
        '07:46'    || Direction.IN  | CheckInOutcome.LATE
        '11:29'    || Direction.IN  | CheckInOutcome.LATE
        '11:30'    || Direction.OUT | CheckInOutcome.OUT
        '16:00'    || Direction.OUT | CheckInOutcome.OUT
    }

    def "a second scan #minutesLater min after the first is #outcome"() {
        given: 'the student was already counted at 07:30'
        def first = at('07:30')

        when:
        def decision = rules.decide(SETTINGS, first.plusSeconds(minutesLater * 60), first)

        then:
        decision.outcome() == outcome

        where:
        minutesLater || outcome
        1            || CheckInOutcome.REPEAT
        2            || CheckInOutcome.REPEAT
        3            || CheckInOutcome.ON_TIME
    }

    def "the school day follows the school's time zone, not UTC"() {
        expect: '23:30 UTC on 13 Dec is already 07:30 on 14 Dec in Manila'
        rules.decide(SETTINGS, Instant.parse('2026-12-13T23:30:00Z'), null).schoolDay() == DAY
    }

    private static Instant at(String localTime) {
        DAY.atTime(LocalTime.parse(localTime)).atZone(MANILA).toInstant()
    }
}
