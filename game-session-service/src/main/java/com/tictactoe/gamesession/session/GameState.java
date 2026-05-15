package com.tictactoe.gamesession.session;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GameState {
    private String id;
    private int boardSize;
    private Player[][] board;
    private String status; // IN_PROGRESS, WIN_X, WIN_O, DRAW
    private int moveCount;
}
