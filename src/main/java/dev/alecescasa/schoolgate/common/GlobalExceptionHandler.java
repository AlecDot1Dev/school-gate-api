package dev.alecescasa.schoolgate.common;

import dev.alecescasa.schoolgate.sis.SisRejectedException;
import dev.alecescasa.schoolgate.sis.SisUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;
import java.util.TreeMap;

/**
 * Turns exceptions into consistent JSON errors (RFC 9457 "problem details"), in one place, so
 * controllers and services never build error responses themselves.
 *
 * <p>Extending {@link ResponseEntityExceptionHandler} gives correct answers for Spring's own errors
 * (malformed JSON, wrong HTTP method, bad parameter types). The methods below add ours.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Not found", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    /** The outside school information system is down, even after retries. */
    @ExceptionHandler(SisUnavailableException.class)
    ProblemDetail sisUnavailable(SisUnavailableException ex) {
        log.warn("SIS unavailable: {}", ex.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "School information system unavailable",
                "The school information system did not respond. Please try again later.");
    }

    /** The outside system refused our request: a problem on the integration side, not the caller's. */
    @ExceptionHandler(SisRejectedException.class)
    ProblemDetail sisRejected(SisRejectedException ex) {
        log.warn("SIS rejected the request: {}", ex.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "School information system error", ex.getMessage());
    }

    /** A database constraint stopped the write, e.g. two requests creating the same thing at once. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail dataConflict(DataIntegrityViolationException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", "The change clashes with existing data.");
    }

    /** Someone else changed the same row first (JPA @Version). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail staleUpdate(OptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", "The record was changed by someone else. Reload and try again.");
    }

    /** Anything unexpected: log the details, but don't leak them to the caller. */
    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Server error", "Something went wrong. Please try again.");
    }

    /** Bean Validation failed on a request body: list every invalid field. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "Invalid request", "One or more fields are invalid.");
        body.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(body);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
