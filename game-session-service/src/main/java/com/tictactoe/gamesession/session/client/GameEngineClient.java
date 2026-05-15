package com.tictactoe.gamesession.session.client;

import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;

public interface GameEngineClient {
    GameState createGame(String gameId, int boardSize);
    GameState makeMove(String gameId, Player player, int row, int col);
    GameState getGame(String gameId);
}
