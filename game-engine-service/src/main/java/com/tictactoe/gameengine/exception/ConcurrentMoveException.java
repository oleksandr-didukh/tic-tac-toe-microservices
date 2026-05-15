package com.tictactoe.gameengine.exception;

/**
 * Thrown when a game move cannot be applied immediately due to another in-flight move.
 */
public class ConcurrentMoveException extends RuntimeException {

    public ConcurrentMoveException(String gameId) {
        super("Concurrent move detected for game: " + gameId + ". Try again.");
    }
}

