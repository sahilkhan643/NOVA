package com.nova.config;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class ApiValidationExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiValidationExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ValidationError> handleStatus(ResponseStatusException exception) {
        String detail = exception.getStatusCode().is5xxServerError()
                ? "An unexpected server error occurred."
                : exception.getReason();
        if (detail == null || detail.isBlank()) detail = "Request could not be completed.";
        return ResponseEntity.status(exception.getStatusCode()).body(error(exception.getStatusCode().value(), detail));
    }

    @ExceptionHandler({ServletRequestBindingException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class, jakarta.validation.ConstraintViolationException.class})
    public ResponseEntity<ValidationError> invalidInput(Exception exception) {
        return ResponseEntity.badRequest().body(error(400, "Check the required details and try again."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ValidationError> missingResource(NoResourceFoundException exception) {
        return ResponseEntity.status(404).body(error(404, "Resource not found."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ValidationError> forbidden(AccessDeniedException exception) {
        return ResponseEntity.status(403).body(error(403, "Access is forbidden."));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ValidationError> unauthenticated(AuthenticationException exception) {
        return ResponseEntity.status(401).body(error(401, "Authentication is required."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ValidationError> unexpected(Exception exception) {
        if (exception instanceof ErrorResponse response) {
            int status = response.getStatusCode().value();
            return ResponseEntity.status(status).headers(response.getHeaders())
                    .body(error(status, status >= 500 ? "An unexpected server error occurred." : "Request could not be completed."));
        }
        log.error("Unhandled API exception of type {}", exception.getClass().getSimpleName());
        return ResponseEntity.internalServerError().body(error(500, "An unexpected server error occurred."));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationError> handleInvalidRequest(MethodArgumentNotValidException exception) {
        String field = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField())
                .findFirst()
                .orElse("");
        String detail = switch (field) {
            case "password", "newPassword" -> "Password must be 12 to 72 characters.";
            case "displayName" -> "Enter a name between 2 and 120 characters.";
            case "email" -> "Enter a valid email address.";
            case "slug" -> "Enter a lowercase slug using letters, numbers, and hyphens.";
            case "name" -> "Enter a name between 1 and 120 characters.";
            case "websiteUrl" -> "Leave the website blank or enter a valid HTTP or HTTPS URL.";
            case "categorySlug" -> "Choose an active catalogue category.";
            case "brand" -> "Choose an active brand. Add it first under Categories & brands if needed.";
            case "priceSource" -> "Enter a verified price source (up to 200 characters).";
            case "description" -> "Enter a product description (up to 2,000 characters).";
            default -> "Check the required details and try again.";
        };
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error(400, detail));
    }

    private ValidationError error(int status, String detail) {
        HttpStatus httpStatus = HttpStatus.resolve(status);
        return new ValidationError(status, httpStatus == null ? "Request failed" : httpStatus.getReasonPhrase(), detail);
    }

    public record ValidationError(int status, String error, String detail) {}
}
