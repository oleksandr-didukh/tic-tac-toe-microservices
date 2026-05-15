package com.tictactoe.gamesession.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gamesession.session.dto.CreateSessionRequest;
import com.tictactoe.gamesession.session.dto.SimulateRequest;
import com.tictactoe.gamesession.session.event.SessionSsePublisher;
import com.tictactoe.gamesession.session.event.SessionStreamEvent;
import com.tictactoe.gamesession.session.service.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import reactor.core.publisher.Flux;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.TEXT_EVENT_STREAM;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class SessionControllerMockMvcTest {

    private static final String SESSION_ID = "mock-session-1";

    private MockMvc localMockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private SessionSsePublisher ssePublisher;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        this.localMockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    void createSession_withBodyAndDefaults() throws Exception {
        GameSession created = new GameSession(SESSION_ID, 4);
        when(sessionService.createSession(4)).thenReturn(created);

        localMockMvc.perform(post("/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSessionRequest(4))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SESSION_ID))
                .andExpect(jsonPath("$.boardSize").value(4));

        verify(sessionService).createSession(4);
    }

    @Test
    void createSession_withoutPayloadUsesDefaultBoardSize() throws Exception {
        when(sessionService.createSession(3)).thenReturn(new GameSession(SESSION_ID, 3));

        localMockMvc.perform(post("/sessions").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SESSION_ID));

        verify(sessionService).createSession(3);
    }

    @Test
    void createSession_invalidBoardSizeReturnsValidationError() throws Exception {
        localMockMvc.perform(post("/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("boardSize", 11))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.validation"));
    }

    @Test
    void simulate_usesProvidedStrategiesAndDelay() throws Exception {
        SimulateRequest request = new SimulateRequest();
        request.setStrategyX("RANDOM");
        request.setStrategyO("HEURISTIC");
        request.setDelayMs(250);

        localMockMvc.perform(post("/sessions/{id}/simulate", SESSION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(sessionService).startSimulation(eq(SESSION_ID), eq("RANDOM"), eq("HEURISTIC"), eq(250L));
    }

    @Test
    void simulate_withoutPayloadDefaultsToRandom() throws Exception {
        localMockMvc.perform(post("/sessions/{id}/simulate", SESSION_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isAccepted());

        verify(sessionService).startSimulation(eq(SESSION_ID), any(), any(), eq(500L));
    }

    @Test
    void streamSession_emitsTextEventStream() throws Exception {
        GameSession session = new GameSession(SESSION_ID, 3);
        session.start();
        when(ssePublisher.getStream(SESSION_ID)).thenReturn(Flux.just(SessionStreamEvent.update(session)));

        String body = localMockMvc.perform(get("/stream/sessions/{id}", SESSION_ID))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString(TEXT_EVENT_STREAM.toString())))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertInstanceOf(String.class, body);
    }

    @Test
    void getSession_delegatesToService() throws Exception {
        GameSession session = new GameSession(SESSION_ID, 3);
        when(sessionService.getSession(SESSION_ID)).thenReturn(session);

        localMockMvc.perform(get("/sessions/{id}", SESSION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SESSION_ID));

        verify(sessionService).getSession(SESSION_ID);
    }

    @Test
    void cancelSession_marksCancellation() throws Exception {
        localMockMvc.perform(delete("/sessions/{id}", SESSION_ID))
                .andExpect(status().isNoContent());

        verify(sessionService).cancelSession(SESSION_ID);
    }
}
