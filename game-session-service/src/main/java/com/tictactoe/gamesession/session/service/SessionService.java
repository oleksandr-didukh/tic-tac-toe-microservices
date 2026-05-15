package com.tictactoe.gamesession.session.service;

import com.tictactoe.gamesession.session.GameSession;

public interface SessionService {
    GameSession createSession(int boardSize);
    void startSimulation(String sessionId, String strategyX, String strategyO, long delayMs);
    void cancelSession(String sessionId);
    GameSession getSession(String sessionId);
}
