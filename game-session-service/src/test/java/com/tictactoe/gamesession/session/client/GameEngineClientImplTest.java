package com.tictactoe.gamesession.session.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gamesession.exception.GameEngineCommunicationException;
import com.tictactoe.gamesession.exception.GameEngineConcurrencyException;
import com.tictactoe.gamesession.exception.GameEngineInvalidRequestException;
import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GameEngineClientImplTest {

    private GameEngineClientImpl client;
    private MockRestServiceServer mockServer;
    private final ObjectMapper mapper = new ObjectMapper();
    private final String engineUrl = "http://localhost:28080";

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        client = new GameEngineClientImpl(builder.build(), engineUrl);
    }

    @Test
    void createGame() throws Exception {
        GameState mockState = new GameState();
        mockState.setId("game-1");
        mockState.setBoardSize(3);

        mockServer.expect(requestTo(engineUrl + "/api/v1/games"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"gameId\":\"game-1\",\"boardSize\":3}"))
                .andRespond(withSuccess(mapper.writeValueAsString(mockState), MediaType.APPLICATION_JSON));

        GameState result = client.createGame("game-1", 3);

        assertNotNull(result);
        assertEquals("game-1", result.getId());
        mockServer.verify();
    }

    @Test
    void makeMove() throws Exception {
        GameState mockState = new GameState();
        mockState.setId("game-1");

        mockServer.expect(requestTo(engineUrl + "/api/v1/games/game-1/move"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"player\":\"X\",\"row\":0,\"col\":0}"))
                .andRespond(withSuccess(mapper.writeValueAsString(mockState), MediaType.APPLICATION_JSON));

        GameState result = client.makeMove("game-1", Player.X, 0, 0);

        assertNotNull(result);
        assertEquals("game-1", result.getId());
        mockServer.verify();
    }

    @Test
    void getGame() throws Exception {
        GameState mockState = new GameState();
        mockState.setId("game-1");

        mockServer.expect(requestTo(engineUrl + "/api/v1/games/game-1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(mapper.writeValueAsString(mockState), MediaType.APPLICATION_JSON));

        GameState result = client.getGame("game-1");

        assertNotNull(result);
        assertEquals("game-1", result.getId());
        mockServer.verify();
    }

    @Test
    void createGameMapsValidationErrorToIllegalArgumentException() {
        mockServer.expect(requestTo(engineUrl + "/api/v1/games"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withBadRequest());

        assertThrows(GameEngineInvalidRequestException.class, () -> client.createGame("game-1", 3));
        mockServer.verify();
    }

    @Test
    void makeMoveMapsConflictToGameEngineConcurrencyException() {
        mockServer.expect(requestTo(engineUrl + "/api/v1/games/game-1/move"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        assertThrows(GameEngineConcurrencyException.class,
                () -> client.makeMove("game-1", Player.X, 0, 0));

        mockServer.verify();
    }

    @Test
    void createGameMapsEngineFaultToGameEngineCommunicationException() {
        mockServer.expect(requestTo(engineUrl + "/api/v1/games"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        assertThrows(GameEngineCommunicationException.class, () -> client.createGame("game-1", 3));
        mockServer.verify();
    }

    @Test
    void getGameMapsNotFoundToGameEngineInvalidRequestException() {
        mockServer.expect(requestTo(engineUrl + "/api/v1/games/game-1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThrows(GameEngineInvalidRequestException.class, () -> client.getGame("game-1"));
        mockServer.verify();
    }

    @Test
    void createGameMapsEngineValidationProblemFromBody() {
        String errorPayload = """
                {"code":"tictactoe.error.invalid-move","message":"Invalid board size"}
                """;

        mockServer.expect(requestTo(engineUrl + "/api/v1/games"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withBadRequest().body(errorPayload));

        GameEngineInvalidRequestException ex = assertThrows(GameEngineInvalidRequestException.class,
                () -> client.createGame("game-1", 3));

        assertEquals("Invalid board size", ex.getMessage());
        mockServer.verify();
    }
}
