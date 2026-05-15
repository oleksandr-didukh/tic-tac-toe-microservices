package com.tictactoe.gamesession.session.service.strategy;

import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MoveStrategyTest {

    @Test
    void testRandomMoveStrategy() {
        RandomMoveStrategy strategy = new RandomMoveStrategy();
        GameState state = new GameState();
        state.setBoardSize(3);
        
        Player[][] board = new Player[3][3];
        // Fill all but one cell
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                board[r][c] = Player.X;
            }
        }
        board[1][1] = null; // Only center is empty
        state.setBoard(board);

        int[] move = strategy.determineNextMove(state);
        assertNotNull(move);
        assertEquals(1, move[0]);
        assertEquals(1, move[1]);
        
        // Fill everything
        board[1][1] = Player.O;
        assertNull(strategy.determineNextMove(state));
    }

    @Test
    void testHeuristicMoveStrategy() {
        HeuristicMoveStrategy strategy = new HeuristicMoveStrategy();
        GameState state = new GameState();
        state.setBoardSize(3);
        
        Player[][] board = new Player[3][3];
        state.setBoard(board); // Completely empty board
        
        // Should pick center for 3x3 (1, 1)
        int[] move = strategy.determineNextMove(state);
        assertNotNull(move);
        assertEquals(1, move[0]);
        assertEquals(1, move[1]);
        
        // Fill center
        board[1][1] = Player.X;
        
        // Should pick first available (0, 0)
        move = strategy.determineNextMove(state);
        assertNotNull(move);
        assertEquals(0, move[0]);
        assertEquals(0, move[1]);
    }
}
