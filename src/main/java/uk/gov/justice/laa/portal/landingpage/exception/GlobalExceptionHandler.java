package uk.gov.justice.laa.portal.landingpage.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.servlet.view.RedirectView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementInputException;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementServerErrorResponse;
import uk.gov.justice.laa.portal.landingpage.dto.AnnouncementValidationErrorResponse;
import uk.gov.justice.laa.portal.landingpage.dto.ClaimEnrichmentResponse;

/**
 * Global exception handler for the application.
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ClaimEnrichmentException.class)
    public ResponseEntity<ClaimEnrichmentResponse> handleClaimEnrichmentException(ClaimEnrichmentException ex) {
        return createErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleValidationExceptions(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Validation exception occurred", ex);
        if (isAnnouncementCreation(request)) {
            List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                    .map(error -> error.getDefaultMessage())
                    .distinct()
                    .sorted()
                    .toList();
            return ResponseEntity.badRequest().body(AnnouncementValidationErrorResponse.of(errors));
        }
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ClaimEnrichmentResponse> handleConstraintViolation(ConstraintViolationException ex) {
        log.warn("Constraint violation occurred", ex);
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    @ExceptionHandler(CreateUserDetailsIncompleteException.class)
    public RedirectView handleCreateUserDetailsIncompleteException(CreateUserDetailsIncompleteException ex) {
        log.warn(
                "A user has tried to skip parts of user creation (usually by changing the URL). Redirecting to user creation screen...");
        return new RedirectView("/admin/user/create/details");
    }

    /**
     * Handle access denied exceptions for API requests only
     * Web requests will be handled by Spring Security's access denied handler or
     * error controller
     */
    @ExceptionHandler({ AuthorizationDeniedException.class, AccessDeniedException.class })
    public ResponseEntity<ClaimEnrichmentResponse> handleAccessException(Exception ex, HttpServletRequest request)
            throws Exception {
        // Only handle API requests (requests that expect JSON responses)
        String acceptHeader = request.getHeader("Accept");
        String contentType = request.getHeader("Content-Type");

        if (isApiRequest(acceptHeader, contentType, request.getRequestURI())) {
            log.warn("Access denied in API request", ex);
            return createErrorResponse(
                    HttpStatus.UNAUTHORIZED,
                    "Access denied");
        }

        // Let web requests be handled by Spring Security's error handling
        throw ex;
    }

    @ExceptionHandler({ UserNotFoundException.class})
    public ResponseEntity<ClaimEnrichmentResponse> handleUserNotFoundExceptionException(Exception ex) {
        log.warn("User not found", ex);
        return createErrorResponse(HttpStatus.NOT_FOUND, "Resource not found");
    }

    @ExceptionHandler({ BadRequestException.class})
    public ResponseEntity<ClaimEnrichmentResponse> handleBadRequestExceptionException(Exception ex) {
        log.warn("Bad request", ex);
        return createErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    /**
     * Handle missing static resources (e.g., favicon.ico)
     * Silently returns 404 without throwing exceptions
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Void> handleNoResourceFoundException(NoResourceFoundException ex) {
        // Browsers automatically request favicon.ico, return clean 404
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }


    /**
     * Handle malformed JSON requests.
     * Returns a generic 400 response without exposing parsing details.
     */

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> handleMalformedJson(HttpMessageNotReadableException ex,
                                                                       HttpServletRequest request) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        boolean announcementUpdate = "PATCH".equals(request.getMethod())
                && pattern != null && "/laa/announcements/{id}".equals(pattern.toString());
        if (isAnnouncementCreation(request) || announcementUpdate) {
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
        if (isApiRequest(request.getHeader("Accept"), request.getHeader("Content-Type"), request.getRequestURI())) {
            log.warn("Malformed JSON request", ex);
            return createErrorResponse(
                    HttpStatus.BAD_REQUEST,
                    "Invalid request"
            );
        }
        throw ex;
    }

    /**
     * Handle generic exceptions for API requests only
     * Web requests will be handled by the error controller
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleGenericException(Exception ex, HttpServletRequest request) {
        if (isAnnouncementCreation(request)) {
            log.error("Failed to create announcement", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(AnnouncementServerErrorResponse.creationFailed());
        }
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern != null && "/laa/announcements/{id}".equals(pattern.toString())) {
            if (ex instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
                return ResponseEntity.status(error.getStatusCode()).body(java.util.Map.of("error", "Invalid request"));
            }
            String action = switch (request.getMethod()) {
                case "GET" -> "retrieving";
                case "PATCH" -> "updating";
                case "DELETE" -> "deleting";
                default -> null;
            };
            if (action != null) {
                log.error("Error {} announcement", action, ex);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(AnnouncementServerErrorResponse.actionFailed(action));
            }
        }
        // Only handle API requests (requests that expect JSON responses)
        String acceptHeader = request.getHeader("Accept");
        String contentType = request.getHeader("Content-Type");

        if (isApiRequest(acceptHeader, contentType, request.getRequestURI())) {
            log.error("Unexpected error in API request", ex);
            return createErrorResponse(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "An error occurred");
        }

        // Let web requests be handled by the error controller
        throw new RuntimeException(ex);
    }

    /**
     * Determine if this is an API request that should return JSON
     */
    private boolean isApiRequest(String acceptHeader, String contentType, String requestUri) {
        // Check if request explicitly asks for JSON
        if (acceptHeader != null && acceptHeader.contains("application/json")) {
            return true;
        }

        // Check if request sends JSON
        if (contentType != null && contentType.contains("application/json")) {
            return true;
        }

        // Check if URI indicates API endpoint
        return requestUri != null && requestUri.startsWith("/api/");
    }

    private boolean isAnnouncementCreation(HttpServletRequest request) {
        return "POST".equals(request.getMethod())
                && (request.getContextPath() + "/laa/announcements").equals(request.getRequestURI());
    }

    private ResponseEntity<ClaimEnrichmentResponse> createErrorResponse(HttpStatus status, String message) {
        return ResponseEntity
                .status(status)
                .body(ClaimEnrichmentResponse.builder()
                        .success(false)
                        .message(message)
                        .build());
    }
}
