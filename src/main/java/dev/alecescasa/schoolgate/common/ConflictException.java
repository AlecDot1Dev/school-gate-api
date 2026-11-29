package dev.alecescasa.schoolgate.common;

/** The request clashes with existing data (e.g. a duplicate student number). Becomes 409 Conflict. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
