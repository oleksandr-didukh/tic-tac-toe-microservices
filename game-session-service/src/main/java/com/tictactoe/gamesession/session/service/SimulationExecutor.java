package com.tictactoe.gamesession.session.service;

@FunctionalInterface
public interface SimulationExecutor {

    void execute(Runnable task);
}
