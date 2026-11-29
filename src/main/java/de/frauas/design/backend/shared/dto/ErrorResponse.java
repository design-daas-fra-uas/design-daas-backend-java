package de.frauas.design.backend.shared.dto;

/** Uniform error body returned by every {@code GlobalExceptionHandler} mapping. */
public record ErrorResponse(String message) {
}
