package dev.alecescasa.schoolgate.checkin;

/** What a scan meant. REPEAT scans are stored for the record but don't change attendance. */
public enum CheckInOutcome {
    ON_TIME, LATE, OUT, REPEAT
}
