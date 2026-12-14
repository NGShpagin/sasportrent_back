package ru.saschoolsport.catalog.exception;

import jakarta.persistence.EntityExistsException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import ru.saschoolsport.web.BaseRestExceptionHandler;
import ru.saschoolsport.web.ErrorResponse;

@Slf4j
@RestControllerAdvice
public class RestExceptionHandler extends BaseRestExceptionHandler {

    @ExceptionHandler(EntityExistsException.class)
    public ResponseEntity<ErrorResponse> handleConflict(EntityExistsException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    @ExceptionHandler(UnresolvedReferenceException.class)
    public ResponseEntity<ErrorResponse> handleUnresolvedReference(UnresolvedReferenceException ex) {
        return error(HttpStatus.CONFLICT, "Unresolved reference", ex.getMessage());
    }

    @ExceptionHandler({MaxUploadSizeExceededException.class, MissingServletRequestPartException.class})
    public ResponseEntity<ErrorResponse> handleUpload(Exception ex) {
        String message = ex instanceof MaxUploadSizeExceededException
                ? "Photo must be at most 5 MB"
                : "Photo is required";
        return error(HttpStatus.BAD_REQUEST, "Bad request", message);
    }

    @ExceptionHandler(StorageUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleStorage(StorageUnavailableException ex) {
        log.error("Photo storage failed: {}", ex.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Storage unavailable", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse framework) {
            HttpStatus status = HttpStatus.valueOf(framework.getStatusCode().value());
            return error(status, status.getReasonPhrase(),
                    status.is4xxClientError() ? ex.getMessage() : "Request failed");
        }
        log.error("Unexpected error", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "An unexpected error occurred");
    }
}
