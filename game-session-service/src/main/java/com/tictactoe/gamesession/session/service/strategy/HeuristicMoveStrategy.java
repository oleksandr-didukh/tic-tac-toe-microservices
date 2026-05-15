package com.tictactoe.gamesession.session.service.strategy;

import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;
import org.springframework.stereotype.Component;

@Component("HEURISTIC")
public class HeuristicMoveStrategy implements MoveStrategy {

    @Override
    public int[] determineNextMove(GameState state) {
        Player[][] board = state.getBoard();
        int size = state.getBoardSize();
        
        int center = size / 2;
        if (board[center][center] == null) {
            return new int[]{center, center};
        }
        
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (board[r][c] == null) {
                    return new int[]{r, c};
                }
            }
        }
        return null;
    }
}
