package com.tictactoe.gamesession.session;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class GameSession {
    private String id;
    private int boardSize;
    private SessionStatus status;
    private Player currentPlayer;
    private GameState currentGameState;
    private List<Move> moves;
    private Long version;
    private String failureReason;

    public GameSession(String id, int boardSize) {
        this.id = id;
        this.boardSize = boardSize;
        this.status = SessionStatus.CREATED;
        this.currentPlayer = Player.X;
        this.moves = new ArrayList<>();
        this.version = null;
        this.failureReason = null;
    }

    public GameSession(String id, int boardSize, SessionStatus status, Player currentPlayer, List<Move> moves, Long version) {
        this(id, boardSize, status, currentPlayer, moves, version, null);
    }

    public GameSession(String id, int boardSize, SessionStatus status, Player currentPlayer, List<Move> moves, Long version, String failureReason) {
        this.id = id;
        this.boardSize = boardSize;
        this.status = status;
        this.currentPlayer = currentPlayer;
        this.moves = new ArrayList<>(moves);
        this.version = version;
        this.failureReason = failureReason;
    }

    public void start() {
        if (this.status != SessionStatus.CREATED) {
            throw new IllegalStateException("Cannot start session from state: " + this.status);
        }
        this.status = SessionStatus.IN_PROGRESS;
    }

    public void finish() {
        if (this.status != SessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("Cannot finish session from state: " + this.status);
        }
        this.status = SessionStatus.FINISHED;
        this.failureReason = null;
    }

    public void cancel() {
        if (this.status != SessionStatus.IN_PROGRESS && this.status != SessionStatus.CREATED) {
            throw new IllegalStateException("Cannot cancel session from state: " + this.status);
        }
        this.status = SessionStatus.CANCELLED;
    }

    public void fail(String reason) {
        if (this.status != SessionStatus.IN_PROGRESS && this.status != SessionStatus.CREATED) {
            throw new IllegalStateException("Cannot fail session from state: " + this.status);
        }
        this.status = SessionStatus.FAILED;
        this.failureReason = reason;
    }

    public void switchPlayer() {
        this.currentPlayer = (this.currentPlayer == Player.X) ? Player.O : Player.X;
    }
}
