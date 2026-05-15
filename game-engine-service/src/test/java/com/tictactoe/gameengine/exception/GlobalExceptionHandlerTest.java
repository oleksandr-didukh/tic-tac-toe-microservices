package com.tictactoe.gameengine.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void handleConcurrentMoveException() {
        ConcurrentMoveException ex = new ConcurrentMoveException("game-1");
        ResponseEntity<ErrorResponse> response = handler.handleConcurrentMoveException(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.EXTERNAL_ERROR_CODE.getCode(), response.getBody().code());
    }

    @Test
    void handleNotFound() {
        GameNotFoundException ex = new GameNotFoundException("game-1");
        ResponseEntity<ErrorResponse> response = handler.handleGameNotFoundException(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.NOT_FOUND.getCode(), response.getBody().code());
    }

    @Test
    void handleInvalidMove() {
        InvalidMoveException ex = new InvalidMoveException("Cell already occupied");
        ResponseEntity<ErrorResponse> response = handler.handleInvalidMoveException(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(GlobalExceptionHandler.ErrorCode.INVALID_MOVE.getCode(), response.getBody().code());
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
}
