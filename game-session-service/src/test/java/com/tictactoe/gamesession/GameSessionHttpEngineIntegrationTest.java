package com.tictactoe.gamesession;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tictactoe.gameengine.exception.InvalidMoveException;
import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gamesession.session.dto.CreateSessionRequest;
import com.tictactoe.gamesession.session.dto.SimulateRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

import static java.lang.Thread.sleep;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        properties = {
                "spring.datasource.url=jdbc:h2:mem:http-engine-integration;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "management.endpoint.health.validate-group-membership=false"
        }
)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ActiveProfiles("test")
class GameSessionHttpEngineIntegrationTest {

    private static final FakeEngineHttpServer FAKE_ENGINE = new FakeEngineHttpServer();

    @DynamicPropertySource
    static void configureEngineUrl(DynamicPropertyRegistry registry) {
        FAKE_ENGINE.start();
        registry.add("game-engine.url", FAKE_ENGINE::baseUrl);
    }

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void clearEngineState() {
        FAKE_ENGINE.clear();
    }

    @AfterAll
    static void shutdownFakeEngine() {
        FAKE_ENGINE.stop();
    }

    @Test
    void shouldRunFullSessionFlowAgainstHttpEngine() throws Exception {
        setupMockMvc();

        String sessionId = createSession(3);
        startSimulation(sessionId, "HEURISTIC", "RANDOM", 1);

        Map<String, Object> finalSession = waitForTerminalStatus(sessionId, Set.of("FINISHED"));
        assertEquals("FINISHED", finalSession.get("status"));
        assertNotNull(finalSession.get("currentGameState"));

        Object moves = finalSession.get("moves");
        assertInstanceOf(List.class, moves);
        assertTrue(((List<?>) moves).size() > 0, "A finished session should contain at least one move");

        assertTrue(FAKE_ENGINE.createCallCount() > 0, "Engine should have been contacted during create");
        assertTrue(FAKE_ENGINE.moveCallCount() > 0, "Engine should have received move requests during simulation");
    }

    @Test
    void shouldExposeReadinessWhenAllDependenciesAreHealthy() throws Exception {
        setupMockMvc();

        mockMvc.perform(get("/health/readiness"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/health/liveness"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldCancelSimulationAndKeepConsistentState() throws Exception {
        setupMockMvc();

        String sessionId = createSession(4);
        startSimulation(sessionId, "RANDOM", "RANDOM", 100);

        mockMvc.perform(delete("/sessions/{id}", sessionId))
                .andExpect(status().isNoContent());

        Map<String, Object> finalSession = waitForTerminalStatus(sessionId, Set.of("CANCELLED"));
        assertEquals("CANCELLED", finalSession.get("status"));
        assertNotNull(finalSession.get("moves"));
    }

    @Test
    void shouldMarkSessionFailedWhenEngineMoveFails() throws Exception {
        setupMockMvc();

        String sessionId = createSession(3);
        FAKE_ENGINE.failNextMove(sessionId);
        startSimulation(sessionId, "RANDOM", "RANDOM", 1);

        Map<String, Object> finalSession = waitForTerminalStatus(sessionId, Set.of("FAILED"));
        assertEquals("FAILED", finalSession.get("status"));
        assertNotNull(finalSession.get("failureReason"));
        assertTrue(finalSession.get("failureReason").toString().contains("Game engine is unavailable"));
    }

    private void setupMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
    }

    private String createSession(int boardSize) throws Exception {
        MvcResult response = mockMvc.perform(post("/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSessionRequest(boardSize))))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Object> session = objectMapper.readValue(response.getResponse().getContentAsString(), new TypeReference<>() {
        });
        return (String) session.get("id");
    }

    private void startSimulation(String sessionId, String strategyX, String strategyO, int delayMs) throws Exception {
        SimulateRequest request = new SimulateRequest();
        request.setStrategyX(strategyX);
        request.setStrategyO(strategyO);
        request.setDelayMs(delayMs);

        mockMvc.perform(post("/sessions/{id}/simulate", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());
    }

    private Map<String, Object> waitForTerminalStatus(String sessionId, Set<String> terminalStates) throws Exception {
        long deadline = System.currentTimeMillis() + Duration.ofSeconds(6).toMillis();
        Map<String, Object> lastSession = null;

        while (System.currentTimeMillis() < deadline) {
            MvcResult result = mockMvc.perform(get("/sessions/{id}", sessionId))
                    .andExpect(status().isOk())
                    .andReturn();

            lastSession = objectMapper.readValue(result.getResponse().getContentAsString(), new TypeReference<>() {
            });
            Object status = lastSession.get("status");
            if (status != null && terminalStates.contains(status.toString())) {
                return lastSession;
            }

            sleep(50);
        }

        fail("Session " + sessionId + " did not reach terminal state. Last known state: " + lastSession);
        return lastSession;
    }

    private static final class FakeEngineHttpServer {
        private static final String API_PREFIX = "/api/v1/games";
        private static final String STATUS_UP = "{\"status\":\"UP\"}";

        private final ObjectMapper objectMapper;
        private final ConcurrentMap<String, Game> games = new ConcurrentHashMap<>();
        private final Set<String> failNextMove = ConcurrentHashMap.newKeySet();
        private final AtomicInteger createCalls = new AtomicInteger();
        private final AtomicInteger moveCalls = new AtomicInteger();
        private volatile int port;
        private volatile HttpServer httpServer;

        FakeEngineHttpServer() {
            this.objectMapper = new ObjectMapper();
        }

        void start() {
            if (httpServer != null) {
                return;
            }
            synchronized (this) {
                if (httpServer != null) {
                    return;
                }
                try {
                    this.port = freePort();
                    this.httpServer = HttpServer.create(new InetSocketAddress(port), 0);
                } catch (IOException e) {
                    throw new IllegalStateException("Failed to create fake game engine HTTP server", e);
                }

                httpServer.createContext("/health", this::handleHealth);
                httpServer.createContext(API_PREFIX, this::handleCreateGame);
                httpServer.createContext(API_PREFIX + "/", this::handleGameById);
                httpServer.setExecutor(null);
                httpServer.start();
            }
        }

        void stop() {
            if (httpServer != null) {
                httpServer.stop(0);
            }
        }

        void clear() {
            games.clear();
            failNextMove.clear();
            moveCalls.set(0);
            createCalls.set(0);
        }

        void failNextMove(String sessionId) {
            failNextMove.add(sessionId);
        }

        String baseUrl() {
            return "http://localhost:" + port;
        }

        int createCallCount() {
            return createCalls.get();
        }

        int moveCallCount() {
            return moveCalls.get();
        }

        private void handleHealth(HttpExchange exchange) throws IOException {
            sendJson(exchange, HttpURLConnection.HTTP_OK, STATUS_UP);
        }

        private void handleCreateGame(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_METHOD, "Method not allowed");
                return;
            }

            createCalls.incrementAndGet();
            String body = readBody(exchange);
            String gameId = null;
            Integer boardSize = null;

            try {
                JsonNode request = objectMapper.readTree(body);
                JsonNode gameIdNode = request.get("gameId");
                JsonNode boardSizeNode = request.get("boardSize");
                gameId = gameIdNode != null ? gameIdNode.asText() : null;
                if (boardSizeNode != null && boardSizeNode.isInt()) {
                    boardSize = boardSizeNode.asInt();
                }
            } catch (Exception ex) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, "Invalid request payload");
                return;
            }

            if (gameId == null || gameId.isBlank() || boardSize == null) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, "Invalid request");
                return;
            }

            try {
                Game game = new Game(gameId, boardSize);
                games.put(gameId, game);
                sendJson(exchange, HttpURLConnection.HTTP_OK, toResponse(game));
            } catch (IllegalArgumentException ex) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, ex.getMessage());
            }
        }

        private void handleGameById(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if (!path.startsWith(API_PREFIX + "/")) {
                sendJsonError(exchange, HttpURLConnection.HTTP_NOT_FOUND, "Endpoint not found");
                return;
            }

            String remainder = path.substring((API_PREFIX + "/").length());
            if (remainder.isBlank()) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, "Game id missing");
                return;
            }

            String gameId = remainder.endsWith("/move")
                    ? remainder.substring(0, remainder.length() - "/move".length())
                    : remainder;

            if (gameId.isBlank()) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, "Invalid game id");
                return;
            }

            if (remainder.endsWith("/move")) {
                handleMove(exchange, gameId);
                return;
            }

            if (remainder.contains("/")) {
                sendJsonError(exchange, HttpURLConnection.HTTP_NOT_FOUND, "Unknown endpoint");
                return;
            }

            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_METHOD, "Method not allowed");
                return;
            }
            Game game = games.get(gameId);
            if (game == null) {
                sendJsonError(exchange, HttpURLConnection.HTTP_NOT_FOUND, "Game not found");
                return;
            }

            sendJson(exchange, HttpURLConnection.HTTP_OK, toResponse(game));
        }

        private void handleMove(HttpExchange exchange, String gameId) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_METHOD, "Method not allowed");
                return;
            }

            moveCalls.incrementAndGet();
            Game game = games.get(gameId);
            if (game == null) {
                sendJsonError(exchange, HttpURLConnection.HTTP_NOT_FOUND, "Game not found");
                return;
            }

            if (failNextMove.remove(gameId)) {
                sendJsonError(exchange, HttpURLConnection.HTTP_INTERNAL_ERROR, "Game engine is unavailable");
                return;
            }

            String body = readBody(exchange);
            try {
                JsonNode request = objectMapper.readTree(body);
                String player = request.path("player").asText();
                int row = request.path("row").asInt();
                int col = request.path("col").asInt();
                game.movePlayer(Player.valueOf(player), row, col);
                sendJson(exchange, HttpURLConnection.HTTP_OK, toResponse(game));
            } catch (InvalidMoveException ex) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, ex.getMessage());
            } catch (IllegalArgumentException ex) {
                sendJsonError(exchange, HttpURLConnection.HTTP_BAD_REQUEST, ex.getMessage());
            }
        }

        private JsonNode toResponse(Game game) {
            try {
                return objectMapper.valueToTree(Map.of(
                        "id", game.getId(),
                        "boardSize", game.getBoardSize(),
                        "status", game.getStatus().name(),
                        "moveCount", game.getMoveCount(),
                        "board", game.getBoard()
                ));
            } catch (Exception ex) {
                throw new IllegalStateException("Could not serialize game state", ex);
            }
        }

        private void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
            byte[] payload = objectMapper.writeValueAsBytes(body);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusCode, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        }

        private void sendJsonError(HttpExchange exchange, int statusCode, String message) throws IOException {
            sendJson(exchange, statusCode, Map.of(
                    "status", statusCode == HttpURLConnection.HTTP_OK ? "UP" : "DOWN",
                    "message", message
            ));
        }

        private String readBody(HttpExchange exchange) throws IOException {
            try (InputStream inputStream = exchange.getRequestBody()) {
                return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        private int freePort() throws IOException {
            try (ServerSocket serverSocket = new ServerSocket(0)) {
                return serverSocket.getLocalPort();
            }
        }
    }
}
