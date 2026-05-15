package com.tictactoe.gamesession.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @Getter
    @RequiredArgsConstructor
    public enum ErrorCode {
        VALIDATION_ERROR_CODE("tictactoe.error.validation"),
        INVALID_PARAMS("tictactoe.error.invalid-params"),
        INVALID_MOVE("tictactoe.error.invalid-move"),
        NOT_FOUND("tictactoe.error.not-found"),
        COMMUNICATION("tictactoe.error.communication"),
        EXTERNAL_ERROR_CODE("tictactoe.error.conflict"),
        INTERNAL_ERROR_CODE("tictactoe.error.internal-server");

        private final String code;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        log.warn("Validation failed: {}", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ErrorCode.VALIDATION_ERROR_CODE.getCode(), errors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolationException(ConstraintViolationException ex) {
        String errors = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining(", "));
        log.warn("Validation failed: {}", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ErrorCode.VALIDATION_ERROR_CODE.getCode(), errors));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        log.warn("Illegal argument: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ErrorCode.INVALID_PARAMS.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(GameEngineInvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleGameEngineInvalidRequestException(GameEngineInvalidRequestException ex) {
        log.warn("Engine rejected request: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ErrorCode.INVALID_MOVE.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(GameEngineCommunicationException.class)
    public ResponseEntity<ErrorResponse> handleGameEngineCommunicationException(GameEngineCommunicationException ex) {
        log.error("Cannot reach game engine dependency: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse(ErrorCode.COMMUNICATION.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(SessionNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleSessionNotFoundException(SessionNotFoundException ex) {
        log.warn("Session not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(ErrorCode.NOT_FOUND.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(GameEngineConcurrencyException.class)
    public ResponseEntity<ErrorResponse> handleGameEngineConcurrencyException(GameEngineConcurrencyException ex) {
        log.warn("Engine move conflict for active simulation: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(ErrorCode.EXTERNAL_ERROR_CODE.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(IllegalStateException ex) {
        log.warn("Illegal state: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(ErrorCode.EXTERNAL_ERROR_CODE.getCode(), ex.getMessage()));
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<ErrorResponse> handleRestClientException(RestClientResponseException ex) {
        log.error("Client error from external service: {}", ex.getMessage(), ex);
        return ResponseEntity.status(ex.getStatusCode())
                .body(new ErrorResponse(ErrorCode.EXTERNAL_ERROR_CODE.getCode(), "The upstream service returned an error."));
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncRequestNotUsableException(AsyncRequestNotUsableException ex) {
        log.debug("Async client connection closed before the response could be written: {}", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        log.error("Unhandled exception occurred", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(ErrorCode.INTERNAL_ERROR_CODE.getCode(), "An unexpected internal error occurred."));
    }
}
