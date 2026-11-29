package de.frauas.design.backend.shared;

import de.frauas.design.backend.shared.dto.ErrorResponse;
import de.frauas.design.backend.shared.exception.ConflictException;
import de.frauas.design.backend.shared.logging.RequestIdFilter;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Centralised exception → HTTP response mapping.
 *
 * <p>Extends {@link ResponseEntityExceptionHandler} so that every standard Spring MVC
 * failure (malformed JSON, missing/mistyped parameters, unsupported method or media type,
 * unknown resource, ...) keeps its correct 4xx status instead of falling through to the
 * catch-all 500 handler. All of them are rendered as {@link ErrorResponse}.</p>
 *
 * <p>The generic handler never exposes raw exception messages to callers.
 * Instead, it logs the full exception server-side and returns only a support reference:
 * the request id from {@link RequestIdFilter}, which also appears on every other log line
 * of the request, so operators can find the whole request in the logs.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Maps "not found" exceptions (e.g. {@code UserNotFoundException}) to 404. */
    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoSuchElementException ex) {
        log.warn("404 Not Found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
    }

    /** Maps invalid input detected by services (e.g. a weak password or unknown group ids) to 400. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException ex) {
        log.warn("400 Bad Request: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(ex.getMessage()));
    }

    /** Maps {@link ConflictException} subtypes (e.g. a duplicate association) to 409. */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex) {
        log.warn("409 Conflict: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(ex.getMessage()));
    }

    /**
     * Maps database constraint violations (e.g. a duplicate unique name or an e-mail
     * registered concurrently) to 409 without leaking SQL details.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("409 Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("The request conflicts with existing data"));
    }

    /** Bean-validation failures on method parameters, rendered as {@code path: message, ...} with 400. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        String msg = ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .collect(Collectors.joining(", "));
        log.warn("400 Constraint violation: {}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(msg));
    }

    /** Maps a failed {@code @PreAuthorize} check to 403 without revealing which rule failed. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        log.warn("403 Access denied");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorResponse("Access denied"));
    }

    /**
     * Bean-validation failures on {@code @Valid @RequestBody} arguments, rendered as
     * {@code field: message, ...}.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining(", "));
        log.warn("400 Validation failed: {}", msg);
        return ResponseEntity.status(status).headers(headers).body(new ErrorResponse(msg));
    }

    /**
     * Single exit point for all standard Spring MVC exceptions: replaces the default
     * {@link ProblemDetail} body with the application's {@link ErrorResponse}.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        String message = body instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail()
                : HttpStatus.valueOf(statusCode.value()).getReasonPhrase();
        log.warn("{} {}: {}", statusCode.value(), ex.getClass().getSimpleName(), message);
        return ResponseEntity.status(statusCode).headers(headers).body(new ErrorResponse(message));
    }

    /**
     * Catch-all handler — logs the full exception and returns only a support reference to
     * the caller. Internal details (class names, SQL errors, file paths) are never sent over
     * the wire.
     *
     * <p>The reference is the request id, so it matches the {@code X-Request-ID} response
     * header and every log line of the request. Outside a request (no id in the logging
     * context) a new UUID is used instead.</p>
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        String reference = MDC.get(RequestIdFilter.MDC_KEY);
        if (reference == null) {
            reference = UUID.randomUUID().toString();
        }
        log.error("[{}] Unhandled exception: {}", reference, ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("An unexpected error occurred. Support reference: " + reference));
    }
}
