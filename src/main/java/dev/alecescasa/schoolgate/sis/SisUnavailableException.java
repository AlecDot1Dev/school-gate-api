package dev.alecescasa.schoolgate.sis;

/** The SIS is down, slow or unreachable. Worth retrying; becomes 503 if it keeps failing. */
public class SisUnavailableException extends RuntimeException {

    public SisUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
