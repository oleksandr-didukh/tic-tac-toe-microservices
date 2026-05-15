package com.tictactoe.gameengine.game.repository;

import com.tictactoe.gameengine.game.Game;
import java.util.Optional;

public interface GameRepository {
    Game save(Game game);
    Optional<Game> findById(String id);
    Optional<Game> findByIdForUpdate(String id);
}
