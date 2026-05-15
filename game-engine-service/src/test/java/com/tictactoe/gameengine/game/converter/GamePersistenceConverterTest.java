package com.tictactoe.gameengine.game.converter;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.GameStatus;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.repository.GameEntity;
import com.tictactoe.gameengine.game.repository.MoveEmbeddable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GamePersistenceConverterTest {

    private final GamePersistenceConverter converter = new GamePersistenceConverter();

    @Test
    void toDomain_ReplaysMovesCorrectly() {
        GameEntity entity = new GameEntity();
        entity.setId("game-1");
        entity.setBoardSize(3);
        entity.setMoves(List.of(
                new MoveEmbeddable(Player.X, 0, 0),
                new MoveEmbeddable(Player.O, 1, 0),
                new MoveEmbeddable(Player.X, 0, 1),
                new MoveEmbeddable(Player.O, 1, 1),
                new MoveEmbeddable(Player.X, 0, 2)
        ));

        Game game = converter.toDomain(entity);

        assertEquals("game-1", game.getId());
        assertEquals(3, game.getBoardSize());
        assertEquals(GameStatus.WIN_X, game.getStatus());
        assertEquals(5, game.getMoveCount());
        assertEquals(Player.X, game.getBoard()[0][0]);
        assertEquals(Player.O, game.getBoard()[1][0]);
        assertEquals(Player.X, game.getBoard()[0][2]);
    }

    @Test
    void toDomain_NullMoves() {
        GameEntity entity = new GameEntity();
        entity.setId("game-empty");
        entity.setBoardSize(3);
        entity.setMoves(null);

        Game game = converter.toDomain(entity);

        assertEquals("game-empty", game.getId());
        assertEquals(0, game.getMoveCount());
    }
}
