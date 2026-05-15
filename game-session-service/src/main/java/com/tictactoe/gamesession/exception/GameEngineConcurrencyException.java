package com.tictactoe.gamesession.exception;

/**
 * Indicates a temporary conflict from the game engine, usually due to concurrent move processing.
 */
public class GameEngineConcurrencyException extends RuntimeException {

    public GameEngineConcurrencyException(String message) {
        super(message);
    }
}
