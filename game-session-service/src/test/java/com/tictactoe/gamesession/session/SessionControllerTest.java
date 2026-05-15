package com.tictactoe.gamesession.session;

import com.tictactoe.gamesession.session.dto.CreateSessionRequest;
import com.tictactoe.gamesession.session.dto.SimulateRequest;
import com.tictactoe.gamesession.session.event.SessionSsePublisher;
import com.tictactoe.gamesession.session.service.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SessionControllerTest {

    private SessionService sessionService;
    private SessionSsePublisher ssePublisher;
    private SessionController controller;

    @BeforeEach
    void setUp() {
        sessionService = mock(SessionService.class);
        ssePublisher = mock(SessionSsePublisher.class);
        controller = new SessionController(sessionService, ssePublisher);
    }

    @Test
    void createSession_WithRequest() {
        GameSession mockSession = new GameSession("sess-1", 4);
        when(sessionService.createSession(4)).thenReturn(mockSession);

        CreateSessionRequest request = new CreateSessionRequest(4);
        ResponseEntity<GameSession> response = controller.createSession(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(mockSession, response.getBody());
    }

    @Test
    void createSession_NullRequest_DefaultsTo3() {
        GameSession mockSession = new GameSession("sess-1", 3);
        when(sessionService.createSession(3)).thenReturn(mockSession);

        ResponseEntity<GameSession> response = controller.createSession(null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(mockSession, response.getBody());
    }

    @Test
    void simulate_WithStrategies() {
        SimulateRequest request = new SimulateRequest();
        request.setStrategyX("stratX");
        request.setStrategyO("stratO");
        request.setDelayMs(100L);

        ResponseEntity<Void> response = controller.simulate("sess-1", request);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        verify(sessionService).startSimulation("sess-1", "stratX", "stratO", 100L);
    }

    @Test
    void simulate_NullRequest_UsesDefaults() {
        ResponseEntity<Void> response = controller.simulate("sess-1", null);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        verify(sessionService).startSimulation(eq("sess-1"), any(), any(), eq(500L)); // Default delay is 500L
    }

    @Test
    void getSession() {
        GameSession mockSession = new GameSession("sess-1", 3);
        when(sessionService.getSession("sess-1")).thenReturn(mockSession);

        ResponseEntity<GameSession> response = controller.getSession("sess-1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(mockSession, response.getBody());
    }

    @Test
    void cancelSession() {
        ResponseEntity<Void> response = controller.cancelSession("sess-1");

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(sessionService).cancelSession("sess-1");
    }
}
