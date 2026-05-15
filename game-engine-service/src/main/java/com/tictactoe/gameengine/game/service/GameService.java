package com.tictactoe.gameengine.game.service;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;

public interface GameService {
    Game createGame(String gameId, int boardSize);
    Game makeMove(String gameId, Player player, int row, int col);
    Game getGame(String gameId);
}
