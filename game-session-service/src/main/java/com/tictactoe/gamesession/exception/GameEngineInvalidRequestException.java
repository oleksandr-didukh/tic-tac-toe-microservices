package com.tictactoe.gamesession.exception;

public class GameEngineInvalidRequestException extends RuntimeException {

    public GameEngineInvalidRequestException(String message) {
        super(message);
    }

    public GameEngineInvalidRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
