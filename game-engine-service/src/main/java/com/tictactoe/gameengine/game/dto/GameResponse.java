package com.tictactoe.gameengine.game.dto;

import com.tictactoe.gameengine.game.GameStatus;
import com.tictactoe.gameengine.game.Player;

public record GameResponse(
    String id,
    int boardSize,
    Player[][] board,
    GameStatus status,
    int moveCount
) {}
