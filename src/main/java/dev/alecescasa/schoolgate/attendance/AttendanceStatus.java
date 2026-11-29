package dev.alecescasa.schoolgate.attendance;

/** A student's status for one school day. ABSENT is never stored: it means "no record that day". */
public enum AttendanceStatus {
    PRESENT, LATE, ABSENT
}
