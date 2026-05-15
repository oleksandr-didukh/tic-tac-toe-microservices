package com.tictactoe.gameengine.game.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gameengine.exception.GameNotFoundException;
import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.dto.CreateGameRequest;
import com.tictactoe.gameengine.game.dto.MoveRequest;
import com.tictactoe.gameengine.game.service.GameService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class GameControllerMockMvcTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private GameService gameService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc localMockMvc;

    @BeforeEach
    void setUp() {
        this.localMockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    void createGame_returnsCreatedState() throws Exception {
        Game game = new Game("game-mock-1", 3);
        when(gameService.createGame("game-mock-1", 3)).thenReturn(game);

        localMockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGameRequest("game-mock-1", 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("game-mock-1"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void createGame_invalidBoardReturnsValidation() throws Exception {
        localMockMvc.perform(post("/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateGameRequest("bad", 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.validation"));
    }

    @Test
    void makeMove_returnsUpdatedGame() throws Exception {
        Game game = new Game("game-mock-2", 3);
        game.movePlayer(Player.X, 0, 0);
        when(gameService.makeMove("game-mock-2", Player.X, 0, 0)).thenReturn(game);

        localMockMvc.perform(post("/games/{gameId}/move", "game-mock-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveRequest(Player.X, 0, 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("game-mock-2"))
                .andExpect(jsonPath("$.moveCount").value(1));
    }

    @Test
    void makeMove_outOfBoundsReturnsValidationError() throws Exception {
        localMockMvc.perform(post("/games/{gameId}/move", "game-mock-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveRequest(Player.X, 6, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.validation"));
    }

    @Test
    void getGame_missingGameReturns404() throws Exception {
        when(gameService.getGame("missing")).thenThrow(new GameNotFoundException("missing"));

        localMockMvc.perform(get("/games/{gameId}", "missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("tictactoe.error.not-found"));
    }
}
