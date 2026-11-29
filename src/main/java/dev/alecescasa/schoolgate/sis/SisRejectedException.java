package dev.alecescasa.schoolgate.sis;

/** The SIS answered with a 4xx error: asking again won't help, so this is never retried. Becomes 502. */
public class SisRejectedException extends RuntimeException {

    public SisRejectedException(String message) {
        super(message);
    }
}
