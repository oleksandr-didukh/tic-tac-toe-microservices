package com.tictactoe.gamesession.session.repository;

import com.tictactoe.gamesession.session.GameSession;
import java.util.Optional;

public interface SessionRepository {
    GameSession save(GameSession session);
    Optional<GameSession> findById(String id);
    Optional<GameSession> findByIdForUpdate(String id);
}
