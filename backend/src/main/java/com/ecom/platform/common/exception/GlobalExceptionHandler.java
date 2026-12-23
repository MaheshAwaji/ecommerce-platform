package com.ecom.platform.common.exception;

import com.ecom.platform.common.response.ApiError;
import com.ecom.platform.common.response.ApiResponse;
import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.stream.Collectors;

/**
 * WHY centralize exception handling here instead of try/catch in every
 * controller method:
 * 1. DRY - one place defines "ResourceNotFoundException -> 404" for the
 *    ENTIRE application, not repeated in 20 controllers.
 * 2. Consistency - every error response follows the same ApiResponse shape.
 * 3. Controllers stay focused on happy-path orchestration; error mapping
 *    is a cross-cutting concern, handled here.
 *
 * @RestControllerAdvice = @ControllerAdvice + @ResponseBody on every method.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage(),
                        List.of(new ApiError(null, "RESOURCE_NOT_FOUND", ex.getMessage()))));
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicate(DuplicateResourceException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(ex.getMessage(),
                        List.of(new ApiError(null, "DUPLICATE_RESOURCE", ex.getMessage()))));
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessRule(BusinessRuleException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ApiResponse.error(ex.getMessage(),
                        List.of(new ApiError(null, ex.getErrorCode(), ex.getMessage()))));
    }

    /**
     * WHY catch OptimisticLockException here: this is the direct outcome of
     * the @Version field on Product (Phase 3 entity design). When two
     * concurrent checkouts race on the same product, one of them gets this
     * exception - we translate it into a client-actionable 409, not a raw 500.
     */
    @ExceptionHandler(OptimisticLockException.class)
    public ResponseEntity<ApiResponse<Void>> handleOptimisticLock(OptimisticLockException ex) {
        String msg = "This item was updated by someone else. Please refresh and try again.";
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(msg,
                        List.of(new ApiError(null, "CONCURRENT_MODIFICATION", msg))));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
        String msg = "The request violates a data integrity constraint.";
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(msg,
                        List.of(new ApiError(null, "DATA_INTEGRITY_VIOLATION", msg))));
    }

    /**
     * WHY handle MethodArgumentNotValidException specifically: this is what
     * Spring throws when @Valid fails on a @RequestBody DTO (e.g. ProductRequest).
     * We convert Spring's FieldError list into our ApiError list so the
     * frontend gets a clean, field-mapped list of validation failures.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        List<ApiError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ApiError(fe.getField(), "VALIDATION_ERROR", fe.getDefaultMessage()))
                .collect(Collectors.toList());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error("Validation failed", errors));
    }

    /**
     * Catch-all - NEVER leak stack traces or exception messages from
     * unexpected exceptions to the client (information disclosure risk).
     * Log the real exception server-side (SLF4J wiring comes in Phase 8);
     * return a generic message to the client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex) {
        String msg = "An unexpected error occurred. Please try again later.";
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(msg,
                        List.of(new ApiError(null, "INTERNAL_ERROR", msg))));
    }
}
