package com.tictactoe.gameengine.game;

import com.tictactoe.gameengine.exception.InvalidMoveException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GameTest {

    @Test
    void testGameInitialization() {
        Game game = new Game("game-1", 3);
        assertEquals(3, game.getBoardSize());
        assertEquals(GameStatus.IN_PROGRESS, game.getStatus());
        assertEquals(0, game.getMoveCount());
        assertNull(game.getBoard()[0][0]);
    }

    @Test
    void testInvalidBoardSize() {
        assertThrows(IllegalArgumentException.class, () -> new Game("game-1", 2));
        assertThrows(IllegalArgumentException.class, () -> new Game("game-1", 7));
    }

    @Test
    void testValidMove() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);
        assertEquals(Player.X, game.getBoard()[0][0]);
        assertEquals(1, game.getMoveCount());
    }

    @Test
    void testOutOfBoundsMove() {
        Game game = new Game("game-1", 3);
        assertThrows(InvalidMoveException.class, () -> game.movePlayer(Player.X, -1, 0));
        assertThrows(InvalidMoveException.class, () -> game.movePlayer(Player.X, 0, 3));
    }

    @Test
    void testCellAlreadyOccupied() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 1, 1);
        assertThrows(InvalidMoveException.class, () -> game.movePlayer(Player.X, 0, 0));
    }

    @Test
    void testMoveAfterGameFinished() {
        Game game = new Game("game-1", 3);
        // X wins on top row
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 1, 0);
        game.movePlayer(Player.X, 0, 1);
        game.movePlayer(Player.O, 1, 1);
        game.movePlayer(Player.X, 0, 2);

        assertEquals(GameStatus.WIN_X, game.getStatus());
        assertThrows(InvalidMoveException.class, () -> game.movePlayer(Player.O, 1, 0));
    }

    @Test
    void testWinRow3x3() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 1, 0);
        game.movePlayer(Player.X, 0, 1);
        game.movePlayer(Player.O, 1, 1);
        game.movePlayer(Player.X, 0, 2);
        assertEquals(GameStatus.WIN_X, game.getStatus());
    }

    @Test
    void testWinColumn4x4() {
        Game game = new Game("game-1", 4);
        game.movePlayer(Player.X, 0, 3);
        game.movePlayer(Player.O, 1, 0);
        game.movePlayer(Player.X, 1, 3);
        game.movePlayer(Player.O, 2, 0);
        game.movePlayer(Player.X, 2, 3);
        game.movePlayer(Player.O, 0, 0);
        game.movePlayer(Player.X, 3, 3);
        assertEquals(GameStatus.WIN_X, game.getStatus());
    }

    @Test
    void testWinMainDiagonal5x5() {
        Game game = new Game("game-1", 5);
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 0, 1);
        game.movePlayer(Player.X, 1, 1);
        game.movePlayer(Player.O, 0, 2);
        game.movePlayer(Player.X, 2, 2);
        game.movePlayer(Player.O, 0, 3);
        game.movePlayer(Player.X, 3, 3);
        game.movePlayer(Player.O, 0, 4);
        game.movePlayer(Player.X, 4, 4);
        assertEquals(GameStatus.WIN_X, game.getStatus());
    }

    @Test
    void testWinAntiDiagonal6x6() {
        Game game = new Game("game-1", 6);
        game.movePlayer(Player.X, 0, 5);
        game.movePlayer(Player.O, 0, 0);
        game.movePlayer(Player.X, 1, 4);
        game.movePlayer(Player.O, 1, 0);
        game.movePlayer(Player.X, 2, 3);
        game.movePlayer(Player.O, 2, 0);
        game.movePlayer(Player.X, 3, 2);
        game.movePlayer(Player.O, 3, 0);
        game.movePlayer(Player.X, 4, 1);
        game.movePlayer(Player.O, 4, 0);
        game.movePlayer(Player.X, 5, 0);
        assertEquals(GameStatus.WIN_X, game.getStatus());
    }

    @Test
    void testDraw3x3() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 0, 1);
        game.movePlayer(Player.X, 0, 2);
        game.movePlayer(Player.O, 1, 1);
        game.movePlayer(Player.X, 1, 0);
        game.movePlayer(Player.O, 2, 0);
        game.movePlayer(Player.X, 1, 2);
        game.movePlayer(Player.O, 2, 2);
        game.movePlayer(Player.X, 2, 1);

        assertEquals(GameStatus.DRAW, game.getStatus());
    }

    @Test
    void testTurnEnforcementRejectsOutOfTurnMove() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);

        InvalidMoveException ex = assertThrows(
                InvalidMoveException.class,
                () -> game.movePlayer(Player.X, 1, 0)
        );
        assertEquals("Not your turn, expected player: O", ex.getMessage());
    }

    @Test
    void testOutOfTurnMoveGetsRejectedAfterWin() {
        Game game = new Game("game-1", 3);
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 1, 0);
        game.movePlayer(Player.X, 0, 1);
        game.movePlayer(Player.O, 1, 1);
        game.movePlayer(Player.X, 0, 2);

        assertEquals(GameStatus.WIN_X, game.getStatus());
        assertThrows(InvalidMoveException.class, () -> game.movePlayer(Player.O, 1, 2));
    }
}
