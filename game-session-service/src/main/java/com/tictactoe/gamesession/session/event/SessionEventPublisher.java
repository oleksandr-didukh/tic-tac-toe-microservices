package com.tictactoe.gamesession.session.event;

import com.tictactoe.gamesession.session.GameSession;

public interface SessionEventPublisher {
    void publishSessionUpdate(GameSession session);
}
