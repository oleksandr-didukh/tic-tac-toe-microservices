package com.tictactoe.gamesession.session.event;

import com.tictactoe.gamesession.session.GameSession;

public record SessionStreamEvent(String name, GameSession session, Long stateVersion) {

    public static SessionStreamEvent update(GameSession session) {
        return new SessionStreamEvent("session-update", session, session != null ? session.getVersion() : null);
    }

    public static SessionStreamEvent serviceShutdown() {
        return new SessionStreamEvent("service-shutdown", null, null);
    }
}
