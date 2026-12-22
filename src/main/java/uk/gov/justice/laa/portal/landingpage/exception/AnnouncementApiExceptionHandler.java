package uk.gov.justice.laa.portal.landingpage.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import uk.gov.justice.laa.portal.landingpage.controller.AnnouncementApiController;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementInputException;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementServerErrorResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementValidationErrorResponse;

/**
 * Error responses for the announcements API. Scoped to {@link AnnouncementApiController} so it
 * takes precedence over {@link GlobalExceptionHandler}, which is shaped for claim enrichment.
 */
@Slf4j
@RestControllerAdvice(assignableTypes = AnnouncementApiController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AnnouncementApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AnnouncementValidationErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        log.warn("Announcement validation failed", ex);
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .distinct()
                .sorted()
                .toList();
        return ResponseEntity.badRequest().body(AnnouncementValidationErrorResponse.of(errors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<AnnouncementValidationErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        log.warn("Invalid announcement request", ex);
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof AnnouncementInputException) {
                return ResponseEntity.badRequest().body(AnnouncementValidationErrorResponse.of(List.of(cause.getMessage())));
            }
            cause = cause.getCause();
        }
        return ResponseEntity.badRequest().body(AnnouncementValidationErrorResponse.of(
                List.of("Request body must be valid JSON with correctly typed fields")));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            return ResponseEntity.status(error.getStatusCode()).body(Map.of("error", "Invalid request"));
        }
        if ("POST".equals(request.getMethod())) {
            log.error("Failed to create announcement", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(AnnouncementServerErrorResponse.creationFailed());
        }
        String action = switch (request.getMethod()) {
            case "PATCH" -> "updating";
            case "DELETE" -> "deleting";
            default -> "retrieving";
        };
        log.error("Error {} announcement", action, ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(AnnouncementServerErrorResponse.actionFailed(action));
    }
}
