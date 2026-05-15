package com.tictactoe.gameengine.game;

import com.tictactoe.gameengine.exception.InvalidMoveException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class Game {
    private String id;
    private int boardSize;
    private Player[][] board;
    private GameStatus status;
    private int moveCount;

    // O(1) tracking arrays and counters
    private int[] rowSums;
    private int[] colSums;
    private int diagSum;
    private int antiDiagSum;

    private Integer lastMoveRow;
    private Integer lastMoveCol;
    private Player lastMovePlayer;
    @Getter(AccessLevel.NONE)
    private List<GameMove> moveHistory;

    // Primary constructor for new games
    public Game(String id, int boardSize) {
        if (boardSize < 3 || boardSize > 6) {
            throw new IllegalArgumentException("Board size must be between 3 and 6");
        }
        this.id = id;
        this.boardSize = boardSize;
        this.board = new Player[boardSize][boardSize];
        this.status = GameStatus.IN_PROGRESS;
        this.moveCount = 0;
        this.rowSums = new int[boardSize];
        this.colSums = new int[boardSize];
        this.diagSum = 0;
        this.antiDiagSum = 0;
        this.lastMoveRow = null;
        this.lastMoveCol = null;
        this.lastMovePlayer = null;
        this.moveHistory = new ArrayList<>();
    }

    public void movePlayer(Player player, int row, int col) {
        if (status != GameStatus.IN_PROGRESS) {
            throw new InvalidMoveException("Cannot place a move, game is already finished");
        }
        if (row < 0 || row >= boardSize || col < 0 || col >= boardSize) {
            throw new InvalidMoveException("Move out of bounds");
        }
        Player expectedPlayer = expectedPlayer();
        if (player != expectedPlayer) {
            throw new InvalidMoveException("Not your turn, expected player: " + expectedPlayer);
        }
        if (board[row][col] != null) {
            throw new InvalidMoveException("Cell is already occupied");
        }

        // Apply move
        board[row][col] = player;
        moveCount++;
        this.lastMoveRow = row;
        this.lastMoveCol = col;
        this.lastMovePlayer = player;
        this.moveHistory.add(new GameMove(player, row, col));

        // Update O(1) counters
        int val = (player == Player.X) ? 1 : -1;
        rowSums[row] += val;
        colSums[col] += val;
        
        // Main diagonal (top-left to bottom-right)
        if (row == col) {
            diagSum += val;
        }
        
        // Anti-diagonal (top-right to bottom-left)
        if (row + col == boardSize - 1) {
            antiDiagSum += val;
        }

        checkWinCondition(player, row, col);
    }

    private Player expectedPlayer() {
        return (moveCount % 2 == 0) ? Player.X : Player.O;
    }

    public List<GameMove> getMoveHistory() {
        return Collections.unmodifiableList(moveHistory);
    }

    private void checkWinCondition(Player player, int row, int col) {
        int winTarget = (player == Player.X) ? boardSize : -boardSize;

        if (rowSums[row] == winTarget || colSums[col] == winTarget || 
            diagSum == winTarget || antiDiagSum == winTarget) {
            status = (player == Player.X) ? GameStatus.WIN_X : GameStatus.WIN_O;
        } else if (moveCount == boardSize * boardSize) {
            status = GameStatus.DRAW;
        }
    }
}
