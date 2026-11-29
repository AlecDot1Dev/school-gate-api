package dev.alecescasa.schoolgate.common;

/** Something the request points at doesn't exist. Becomes 404 Not Found. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
