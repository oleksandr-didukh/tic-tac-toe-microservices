package com.tictactoe.gamesession.exception;

public class GameEngineCommunicationException extends RuntimeException {

    public GameEngineCommunicationException(String message) {
        super(message);
    }

    public GameEngineCommunicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
