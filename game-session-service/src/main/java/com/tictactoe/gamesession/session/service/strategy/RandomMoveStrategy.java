package com.tictactoe.gamesession.session.service.strategy;

import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;

import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component("RANDOM")
public class RandomMoveStrategy implements MoveStrategy {
    private final Random random = new Random();

    @Override
    public int[] determineNextMove(GameState state) {
        List<int[]> emptyCells = new ArrayList<>();
        Player[][] board = state.getBoard();
        for (int r = 0; r < state.getBoardSize(); r++) {
            for (int c = 0; c < state.getBoardSize(); c++) {
                if (board[r][c] == null) {
                    emptyCells.add(new int[]{r, c});
                }
            }
        }
        if (emptyCells.isEmpty()) return null;
        return emptyCells.get(random.nextInt(emptyCells.size()));
    }
}
