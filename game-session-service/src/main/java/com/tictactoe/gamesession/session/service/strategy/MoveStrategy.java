package com.tictactoe.gamesession.session.service.strategy;

import com.tictactoe.gamesession.session.GameState;

public interface MoveStrategy {
    int[] determineNextMove(GameState state);
}
