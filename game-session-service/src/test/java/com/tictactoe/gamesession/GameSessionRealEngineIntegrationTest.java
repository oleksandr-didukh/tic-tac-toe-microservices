package com.tictactoe.gamesession;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.client.GameEngineClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        properties = {
                "spring.datasource.url=jdbc:h2:mem:real-session-integration;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "management.endpoint.health.validate-group-membership=false"
        }
)
@Import(GameSessionRealEngineIntegrationTest.InMemoryEngineClientTestConfig.class)
class GameSessionRealEngineIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private InMemoryEngineClient inMemoryEngineClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setupMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
    }

    @AfterEach
    void clearEngineState() {
        inMemoryEngineClient.clear();
    }

    @Test
    void createAndSimulateSessionAgainstRealEngineOverHttp() throws Exception {
        MvcResult createResponse = mockMvc.perform(post("/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("boardSize", 3))))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Object> createdSession = objectMapper.readValue(createResponse.getResponse().getContentAsString(), Map.class);
        String sessionId = (String) createdSession.get("id");
        assertNotNull(sessionId);

        mockMvc.perform(post("/sessions/{id}/simulate", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("strategyX", "HEURISTIC", "strategyO", "HEURISTIC", "delayMs", 1))))
                .andExpect(status().isAccepted());

        Map<String, Object> finalSession = waitForTerminalSession(sessionId);
        assertEquals("FINISHED", finalSession.get("status"));
        assertNull(finalSession.get("failureReason"));

        Object moves = finalSession.get("moves");
        assertTrue(moves instanceof List<?> moveList && !moveList.isEmpty(), "Session should contain real move history");

        Object gameState = finalSession.get("currentGameState");
        assertTrue(gameState instanceof Map<?, ?>, "Session should include game state fetched from the engine");
        String gameStatus = String.valueOf(((Map<?, ?>) gameState).get("status"));
        assertTrue(Set.of("WIN_X", "WIN_O", "DRAW").contains(gameStatus),
                "Game status should be a terminal outcome");

        Object board = ((Map<?, ?>) gameState).get("board");
        assertTrue(board instanceof List<?> rows && ((List<?>) rows).size() == 3, "Board should keep configured size metadata");
    }

    @TestConfiguration
    static class InMemoryEngineClientTestConfig {

        @Bean
        @Primary
        GameEngineClient gameEngineClient() {
            return new InMemoryEngineClient();
        }
    }

    private static class InMemoryEngineClient implements GameEngineClient {

        private final ConcurrentMap<String, Game> games = new ConcurrentHashMap<>();

        void clear() {
            games.clear();
        }

        @Override
        public synchronized GameState createGame(String gameId, int boardSize) {
            if (games.containsKey(gameId)) {
                throw new IllegalArgumentException("Game with id " + gameId + " already exists");
            }

            Game game = new Game(gameId, boardSize);
            games.put(gameId, game);
            return toGameState(game);
        }

        @Override
        public synchronized GameState makeMove(String gameId, com.tictactoe.gamesession.session.Player player, int row, int col) {
            Game game = games.get(gameId);
            if (game == null) {
                throw new IllegalArgumentException("Game not found: " + gameId);
            }
            game.movePlayer(Player.valueOf(player.name()), row, col);
            return toGameState(game);
        }

        @Override
        public synchronized GameState getGame(String gameId) {
            Game game = Optional.ofNullable(games.get(gameId))
                    .orElseThrow(() -> new IllegalArgumentException("Game not found: " + gameId));
            return toGameState(game);
        }

        private GameState toGameState(Game game) {
            GameState state = new GameState();
            state.setId(game.getId());
            state.setBoardSize(game.getBoardSize());
            state.setMoveCount(game.getMoveCount());
            state.setStatus(game.getStatus().name());
            state.setBoard(toBoard(game));
            return state;
        }

        private com.tictactoe.gamesession.session.Player[][] toBoard(Game game) {
            int size = game.getBoardSize();
            com.tictactoe.gamesession.session.Player[][] board = new com.tictactoe.gamesession.session.Player[size][size];
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    Player enginePlayer = game.getBoard()[row][col];
                    board[row][col] = enginePlayer == null ? null : com.tictactoe.gamesession.session.Player.valueOf(enginePlayer.name());
                }
            }
            return board;
        }

    }

    private Map<String, Object> waitForTerminalSession(String sessionId) throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        Map<String, Object> latest = null;

        while (System.currentTimeMillis() < deadline) {
            MvcResult response = mockMvc.perform(get("/sessions/{id}", sessionId))
                    .andExpect(status().isOk())
                    .andReturn();
            latest = objectMapper.readValue(response.getResponse().getContentAsString(), Map.class);
            Object status = latest.get("status");
            if ("FINISHED".equals(status) || "FAILED".equals(status) || "CANCELLED".equals(status)) {
                return latest;
            }
            Thread.sleep(50);
        }

        fail("Session did not reach a terminal state. Latest session: " + latest);
        return latest;
    }
}
