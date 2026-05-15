package com.tictactoe.gameengine.game.converter;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.GameStatus;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.dto.GameResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebConverterTest {

    private final WebConverter converter = new WebConverter();

    @Test
    void toResponse() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);

        GameResponse response = converter.toResponse(game);

        assertEquals("game-1", response.id());
        assertEquals(3, response.boardSize());
        assertEquals(GameStatus.IN_PROGRESS, response.status());
        assertEquals(1, response.moveCount());
        assertEquals(Player.X, response.board()[0][0]);
    }
}
