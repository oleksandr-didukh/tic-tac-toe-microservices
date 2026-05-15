package com.tictactoe.gameengine.game.converter;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.repository.GameEntity;
import com.tictactoe.gameengine.game.repository.MoveEmbeddable;
import org.springframework.stereotype.Component;

@Component
public class GamePersistenceConverter {

    public Game toDomain(GameEntity entity) {
        Game game = new Game(entity.getId(), entity.getBoardSize());
        
        // Replay all moves to perfectly reconstruct the board and O(1) counters in memory
        if (entity.getMoves() != null) {
            for (MoveEmbeddable move : entity.getMoves()) {
                game.movePlayer(move.getPlayer(), move.getMoveRow(), move.getMoveCol());
            }
        }
        
        return game;
    }
}
