package dev.alecescasa.schoolgate.school;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * A school's attendance rules as a record: immutable, with equals/hashCode/toString generated.
 *
 * @param zone         the school's time zone; a school day is decided in local time
 * @param inFrom       scans from this time count as arrivals
 * @param outFrom      scans from this time count as departures
 * @param lateAfter    arrivals after this minute are late
 * @param repeatWindow a second scan within this window is ignored as a repeat
 */
public record AttendanceSettings(ZoneId zone, LocalTime inFrom, LocalTime outFrom,
                                 LocalTime lateAfter, Duration repeatWindow) {
}
