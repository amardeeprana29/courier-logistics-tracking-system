package com.courier.logistics.exception;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);


    // ==================================================
    // 1. BAD REQUEST - 400
    // ==================================================

		    @ExceptionHandler({
		        InvalidRatingException.class,
		        InvalidSortDirectionException.class,
		        InvalidDeliveryAgentUpdateException.class,
		        InvalidWarehouseRequestException.class,
		        InvalidShipmentRequestException.class,
		        InvalidShipmentStatusException.class,
		        InvalidPackageRequestException.class,
		        InvalidPaymentRequestException.class,
		        InvalidTrackingHistoryRequestException.class,
		        InvalidAccountRequestException.class
		})
		public ResponseEntity<Map<String, Object>> handleBadRequest(
		        RuntimeException ex) {
		
		    return buildErrorResponse(
		            HttpStatus.BAD_REQUEST,
		            ex.getMessage());
		}
	
	 // ==================================================
	 // 2. RESOURCE NOT FOUND - 404
	// ==================================================

		 @ExceptionHandler({
		     IdNotFoundException.class,
		     NoCustomerFoundException.class,
		     NoDeliveryAgentFoundException.class,
		     WarehouseNotFoundException.class,
		     ShipmentNotFoundException.class,
		     PackageNotFoundException.class,
		     NoPaymentFoundException.class,
		     NoTrackingHistoryFoundException.class,
		     AccountNotFoundException.class
		 })
		 public ResponseEntity<Map<String, Object>> handleNotFound(
		         RuntimeException ex) {

		     return buildErrorResponse(
		             HttpStatus.NOT_FOUND,
		             ex.getMessage());
		 }
		 
    // ==================================================
    // 3. BUSINESS CONFLICT - 409
    // ==================================================

		 @ExceptionHandler({
			    EmailAlreadyExistsException.class,
			    ContactAlreadyExistsException.class,
			    CustomerAlreadyInactiveException.class,
			    CustomerConflictException.class,
			    DeliveryAgentAlreadyExistsException.class,
			    DeliveryAgentAlreadyInactiveException.class,
			    DeliveryAgentConflictException.class,
			    WarehouseAlreadyExistsException.class,
			    WarehouseAlreadyInactiveException.class,
			    WarehouseCapacityExceededException.class,
			    WarehouseConflictException.class,
			    WarehouseHasShipmentsException.class,
			    ShipmentConflictException.class,
			    InvalidShipmentStatusTransitionException.class,
			    PaymentConflictException.class,
			    AccountConflictException.class
			})
    public ResponseEntity<Map<String, Object>> handleConflict(
            RuntimeException ex) {

        return buildErrorResponse(
                HttpStatus.CONFLICT,
                ex.getMessage());
    }


    // ==================================================
    // 4. DTO VALIDATION - 400
    // ==================================================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        error -> error.getDefaultMessage() == null
                                ? "Invalid value"
                                : error.getDefaultMessage(),
                        (first, second) -> first,
                        LinkedHashMap::new
                ));

        ex.getBindingResult().getGlobalErrors().forEach(error ->
                errors.putIfAbsent(
                        error.getObjectName(),
                        error.getDefaultMessage() == null
                                ? "Invalid request"
                                : error.getDefaultMessage()
                ));

        Map<String, Object> response = createErrorBody(
                HttpStatus.BAD_REQUEST,
                "Validation failed");

        response.put("errors", errors);

        return ResponseEntity.badRequest().body(response);
    }


    // ==================================================
    // 5. INVALID JSON / ENUM - 400
    // ==================================================

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidBody(
            HttpMessageNotReadableException ex) {

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Request body contains invalid or unreadable data");
    }


    // ==================================================
    // 6. ARGUMENT TYPE MISMATCH - 400
    // ==================================================

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex) {

        String expectedType = ex.getRequiredType() == null
                ? "a valid value"
                : ex.getRequiredType().getSimpleName();

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Invalid value for parameter '" + ex.getName()
                        + "'. Expected: " + expectedType);
    }


    // ==================================================
    // 7. MISSING REQUEST PARAMETER - 400
    // ==================================================

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleMissingParameter(
            MissingServletRequestParameterException ex) {

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Required parameter '" + ex.getParameterName()
                        + "' is missing");
    }


    // ==================================================
    // 8. CONSTRAINT VALIDATION - 400
    // ==================================================

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConstraintViolation(
            ConstraintViolationException ex) {

        Map<String, String> errors = new LinkedHashMap<>();

        ex.getConstraintViolations().forEach(violation ->
                errors.putIfAbsent(
                        violation.getPropertyPath().toString(),
                        violation.getMessage()
                ));

        Map<String, Object> response = createErrorBody(
                HttpStatus.BAD_REQUEST,
                "Validation failed");

        response.put("errors", errors);

        return ResponseEntity.badRequest().body(response);
    }


    // ==================================================
    // 9. CONTROLLER METHOD VALIDATION
    // ==================================================

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, Object>> handleMethodValidation(
            HandlerMethodValidationException ex) {

        if (ex.isForReturnValue()) {

            logger.error("Controller return value validation failed", ex);

            return buildErrorResponse(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "An unexpected server error occurred");
        }

        return buildErrorResponse(
                HttpStatus.BAD_REQUEST,
                "Request parameter validation failed");
    }


    // ==================================================
    // 10. DUPLICATE DATABASE RECORD - 409
    // ==================================================

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateKey(
            DuplicateKeyException ex) {

        return buildErrorResponse(
                HttpStatus.CONFLICT,
                "A record with the provided unique details already exists");
    }


    // ==================================================
    // 11. DATABASE INTEGRITY VIOLATION - 409
    // ==================================================

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(
            DataIntegrityViolationException ex) {

        logger.warn("Database integrity constraint violation", ex);

        return buildErrorResponse(
                HttpStatus.CONFLICT,
                "The operation violates a database integrity constraint");
    }


    // ==================================================
    // 12. TRANSACTIONAL LOCKING FAILURE - 503
    // ==================================================

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleLockingFailure(
            PessimisticLockingFailureException ex) {

        logger.warn("Transactional locking failure", ex);

        return buildErrorResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The resource is temporarily busy. Please try again");
    }


    // ==================================================
    // 13. UNSUPPORTED HTTP METHOD - 405
    // ==================================================

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleUnsupportedMethod(
            HttpRequestMethodNotSupportedException ex) {

        return ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(ex.getHeaders())
                .body(createErrorBody(
                        HttpStatus.METHOD_NOT_ALLOWED,
                        "HTTP method is not supported for this endpoint"));
    }


    // ==================================================
    // 14. UNSUPPORTED MEDIA TYPE - 415
    // ==================================================

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException ex) {

        return buildErrorResponse(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Request content type is not supported");
    }


    // ==================================================
    // 15. ENDPOINT NOT FOUND - 404
    // ==================================================

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleEndpointNotFound(
            NoResourceFoundException ex) {

        return buildErrorResponse(
                HttpStatus.NOT_FOUND,
                "Requested endpoint was not found");
    }


    // ==================================================
    // 16. UNEXPECTED SERVER ERROR - 500
    // ==================================================

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpectedException(
            Exception ex) {

        logger.error("Unexpected application error", ex);

        return buildErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected server error occurred");
    }


    // ==================================================
    // REUSABLE ERROR RESPONSE HELPERS
    // ==================================================

    private Map<String, Object> createErrorBody(
            HttpStatus status,
            String message) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("timestamp", LocalDateTime.now());
        response.put("status", status.value());
        response.put("error", status.getReasonPhrase());
        response.put("message",
                message == null ? status.getReasonPhrase() : message);

        return response;
    }


    private ResponseEntity<Map<String, Object>> buildErrorResponse(
            HttpStatus status,
            String message) {

        return ResponseEntity
                .status(status)
                .body(createErrorBody(status, message));
    }
    
	 // ==================================================
	 // SECURITY - AUTHENTICATION FAILURE - 401
	 // ==================================================
	
	 @ExceptionHandler(AuthenticationException.class)
	 public ResponseEntity<Map<String, Object>>
	         handleAuthenticationFailure(
	                 AuthenticationException ex) {
	
	     return buildErrorResponse(
	             HttpStatus.UNAUTHORIZED,
	             "Authentication failed");
	 }


	 // ==================================================
	 // SECURITY - ACCESS DENIED - 403
	 // ==================================================
	
	 @ExceptionHandler(AccessDeniedException.class)
	 public ResponseEntity<Map<String, Object>>
	         handleAccessDenied(
	                 AccessDeniedException ex) {
	
	     return buildErrorResponse(
	             HttpStatus.FORBIDDEN,
	             "Access denied");
	 }
	 

	 // ==================================================
	 // AI 
	 // ==================================================
	
	// AI Service Unavailable - HTTP 503

	 @ExceptionHandler(AiServiceUnavailableException.class)
	 public ResponseEntity<Map<String, Object>>
	         handleAiServiceUnavailable(
	                 AiServiceUnavailableException ex) {

	     Map<String, Object> error = new LinkedHashMap<>();

	     error.put("timestamp", java.time.LocalDateTime.now());
	     error.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
	     error.put("error", "Service Unavailable");
	     error.put("message", ex.getMessage());

	     return ResponseEntity
	             .status(HttpStatus.SERVICE_UNAVAILABLE)
	             .body(error);
	 }
	 
	// AI Rate Limit Exceeded - HTTP 429

	 @ExceptionHandler(AiRateLimitException.class)
	 public ResponseEntity<Map<String, Object>>
	         handleAiRateLimit(AiRateLimitException ex) {

	     Map<String, Object> error = new LinkedHashMap<>();

	     error.put("timestamp", java.time.LocalDateTime.now());
	     error.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
	     error.put("error", "Too Many Requests");
	     error.put("message", ex.getMessage());

	     return ResponseEntity
	             .status(HttpStatus.TOO_MANY_REQUESTS)
	             .body(error);
	 }
}