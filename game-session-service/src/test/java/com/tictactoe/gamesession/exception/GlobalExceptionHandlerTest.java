package com.tictactoe.gamesession.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleIllegalArgumentException() {
        IllegalArgumentException ex = new IllegalArgumentException("Bad input");
        ResponseEntity<ErrorResponse> response = handler.handleIllegalArgumentException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.INVALID_PARAMS.getCode(), response.getBody().code());
    }

    @Test
    void handleIllegalStateException() {
        IllegalStateException ex = new IllegalStateException("Bad state");
        ResponseEntity<ErrorResponse> response = handler.handleIllegalStateException(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.EXTERNAL_ERROR_CODE.getCode(), response.getBody().code());
    }

    @Test
    void handleGameEngineInvalidRequestException() {
        GameEngineInvalidRequestException ex = new GameEngineInvalidRequestException("Invalid move");
        ResponseEntity<ErrorResponse> response = handler.handleGameEngineInvalidRequestException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.INVALID_MOVE.getCode(), response.getBody().code());
    }

    @Test
    void handleGameEngineCommunicationException() {
        GameEngineCommunicationException ex = new GameEngineCommunicationException("Engine unavailable");
        ResponseEntity<ErrorResponse> response = handler.handleGameEngineCommunicationException(ex);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.COMMUNICATION.getCode(), response.getBody().code());
    }

    @Test
    void handleSessionNotFoundException() {
        SessionNotFoundException ex = new SessionNotFoundException("sess-1");
        ResponseEntity<ErrorResponse> response = handler.handleSessionNotFoundException(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.NOT_FOUND.getCode(), response.getBody().code());
    }

    @Test
    void handleGenericException() {
        Exception ex = new Exception("Server down");
        ResponseEntity<ErrorResponse> response = handler.handleGenericException(ex);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.INTERNAL_ERROR_CODE.getCode(), response.getBody().code());
    }

    @Test
    void handleValidationException() {
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);
        FieldError fieldError = new FieldError("object", "field", "must not be null");

        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fieldError));

        ResponseEntity<ErrorResponse> response = handler.handleValidationException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.VALIDATION_ERROR_CODE.getCode(), response.getBody().code());
    }

    @Test
    void handleConstraintViolationException() {
        ConstraintViolation<?> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("property");
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("is invalid");
        
        ConstraintViolationException ex = new ConstraintViolationException(Set.of(violation));

        ResponseEntity<ErrorResponse> response = handler.handleConstraintViolationException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.VALIDATION_ERROR_CODE.getCode(), response.getBody().code());
        assertTrue(response.getBody().message().contains("property: is invalid"));
    }
    
    @Test
    void handleRestClientException() {
        RestClientResponseException ex = mock(RestClientResponseException.class);
        when(ex.getStatusCode()).thenReturn(HttpStatus.BAD_GATEWAY);
        when(ex.getMessage()).thenReturn("Gateway Timeout");
        
        ResponseEntity<ErrorResponse> response = handler.handleRestClientException(ex);
        
        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.EXTERNAL_ERROR_CODE.getCode(), response.getBody().code());
    }

    @Test
    void handleAsyncRequestNotUsableException() {
        AsyncRequestNotUsableException ex = new AsyncRequestNotUsableException("Broken pipe");

        assertDoesNotThrow(() -> handler.handleAsyncRequestNotUsableException(ex));
    }
}
