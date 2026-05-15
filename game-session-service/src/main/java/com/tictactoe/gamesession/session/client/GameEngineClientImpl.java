package com.tictactoe.gamesession.session.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gamesession.exception.ErrorResponse;
import com.tictactoe.gamesession.exception.GameEngineCommunicationException;
import com.tictactoe.gamesession.exception.GameEngineConcurrencyException;
import com.tictactoe.gamesession.exception.GameEngineInvalidRequestException;
import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
public class GameEngineClientImpl implements GameEngineClient {

    private static final String API_BASE_PATH = "/api/v1/games";

    private final RestClient restClient;
    private final String engineUrl;
    private final ObjectMapper objectMapper;

    public GameEngineClientImpl(RestClient restClient, @Value("${game-engine.url:http://localhost:28080}") String engineUrl) {
        this.restClient = restClient;
        this.engineUrl = normalizeEngineUrl(engineUrl);
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public GameState createGame(String gameId, int boardSize) {
        return execute(restClient.post()
                .uri(buildEngineUri(API_BASE_PATH))
                .body(Map.of("gameId", gameId, "boardSize", boardSize)),
                "creating game");
    }

    @Override
    public GameState makeMove(String gameId, Player player, int row, int col) {
        return execute(restClient.post()
                .uri(buildEngineUri(API_BASE_PATH + "/{gameId}/move"), gameId)
                .body(Map.of("player", player, "row", row, "col", col)),
                "making move");
    }

    @Override
    public GameState getGame(String gameId) {
        return execute(restClient.get()
                .uri(buildEngineUri(API_BASE_PATH + "/{gameId}"), gameId),
                "fetching game state");
    }

    private GameState execute(RestClient.RequestHeadersSpec<?> request, String operation) {
        try {
            return request.exchange((httpRequest, response) -> {
                int statusCode = response.getStatusCode().value();
                if (statusCode >= 400 && statusCode < 500) {
                    String body = response.bodyTo(String.class);
                    log.debug("Game engine rejected request while {}: HTTP {}", operation, statusCode);
                    String message = Optional.ofNullable(extractErrorMessage(body))
                            .orElse("Game engine rejected " + operation + " request: " + response.getStatusCode());
                    if (statusCode == 409) {
                        throw new GameEngineConcurrencyException(message);
                    }
                    throw new GameEngineInvalidRequestException(message);
                }
                if (statusCode >= 500) {
                    throw new GameEngineCommunicationException("Game engine failed while " + operation + ": " + response.getStatusCode());
                }
                return response.bodyTo(GameState.class);
            });
        } catch (RestClientException ex) {
            throw new GameEngineCommunicationException("Unable to communicate with game engine while " + operation + ".", ex);
        }
    }

    private String normalizeEngineUrl(String engineUrl) {
        if (engineUrl == null || engineUrl.isBlank()) {
            return "";
        }
        return engineUrl.endsWith("/") ? engineUrl.substring(0, engineUrl.length() - 1) : engineUrl;
    }

    private String buildEngineUri(String path) {
        return engineUrl + path;
    }

    private String extractErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }

        try {
            ErrorResponse parsed = objectMapper.readValue(responseBody, ErrorResponse.class);
            if (parsed != null && parsed.message() != null && !parsed.message().isBlank()) {
                return parsed.message();
            }
            if (parsed != null && parsed.code() != null && !parsed.code().isBlank()) {
                return parsed.code();
            }
        } catch (JsonProcessingException ex) {
            log.debug("Could not parse engine error payload: {}", responseBody);
        }

        return responseBody;
    }
}
