package com.tictactoe.gameengine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gameengine.game.GameStatus;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.dto.CreateGameRequest;
import com.tictactoe.gameengine.game.dto.MoveRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class GameEngineIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
    }

    @Test
    void testFullGameFlow() throws Exception {
        String gameId = "int-game-1";

        // 1. Create Game
        CreateGameRequest createRequest = new CreateGameRequest(gameId, 3);

        mockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId))
                .andExpect(jsonPath("$.status").value(GameStatus.IN_PROGRESS.name()));

        // 2. Make Moves to win
        movePlayer(gameId, Player.X, 0, 0);
        movePlayer(gameId, Player.O, 1, 0);
        movePlayer(gameId, Player.X, 0, 1);
        movePlayer(gameId, Player.O, 1, 1);

        // Winning move
        MoveRequest winMove = new MoveRequest(Player.X, 0, 2);

        mockMvc.perform(post("/games/{gameId}/move", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(winMove)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(GameStatus.WIN_X.name()));

        // 3. Get Game to verify state
        mockMvc.perform(get("/games/{gameId}", gameId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(GameStatus.WIN_X.name()))
                .andExpect(jsonPath("$.moveCount").value(5));
    }

    @Test
    void testInvalidMoveReturns400() throws Exception {
        String gameId = "int-game-2";

        CreateGameRequest createRequest = new CreateGameRequest(gameId, 3);

        mockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk());

        // Out of bounds move
        MoveRequest badMove = new MoveRequest(Player.X, 5, 5);

        mockMvc.perform(post("/games/{gameId}/move", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badMove)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.invalid-move"));
    }

    @Test
    void testGetMissingGameReturns404() throws Exception {
        mockMvc.perform(get("/games/{gameId}", "missing-game-1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("tictactoe.error.not-found"));
    }

    @Test
    void testValidationFailureReturns400() throws Exception {
        CreateGameRequest invalidRequest = new CreateGameRequest("", 10); // Invalid: blank, > 6

        mockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.validation"));
    }

    @Test
    void testConcurrentMoveRequestsKeepStateConsistent() throws Exception {
        String gameId = "int-game-3";

        CreateGameRequest createRequest = new CreateGameRequest(gameId, 3);
        mockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk());

        MoveRequest firstMove = new MoveRequest(Player.X, 0, 0);
        MoveRequest secondMove = new MoveRequest(Player.X, 1, 1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);

        Callable<Integer> moveTask = () -> {
            startGate.await();
            return mockMvc.perform(post("/games/{gameId}/move", gameId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(firstMove)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };

        Callable<Integer> secondTask = () -> {
            startGate.await();
            return mockMvc.perform(post("/games/{gameId}/move", gameId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(secondMove)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };

        Future<Integer> firstFuture = executor.submit(moveTask);
        Future<Integer> secondFuture = executor.submit(secondTask);

        startGate.countDown();

        int firstStatus = firstFuture.get();
        int secondStatus = secondFuture.get();

        Set<Integer> statuses = new HashSet<>();
        statuses.add(firstStatus);
        statuses.add(secondStatus);

        assertTrue(statuses.contains(200));
        assertFalse(statuses.size() == 1 && statuses.contains(200));

        mockMvc.perform(get("/games/{gameId}", gameId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveCount").value(1));

        executor.shutdownNow();
    }

    private void movePlayer(String gameId, Player player, int row, int col) throws Exception {
        MoveRequest req = new MoveRequest(player, row, col);

        mockMvc.perform(post("/games/{gameId}/move", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());
    }
}
