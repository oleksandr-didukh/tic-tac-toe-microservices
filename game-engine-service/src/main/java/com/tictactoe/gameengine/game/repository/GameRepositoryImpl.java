package com.tictactoe.gameengine.game.repository;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.GameMove;
import com.tictactoe.gameengine.game.converter.GamePersistenceConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class GameRepositoryImpl implements GameRepository {

    private final SpringDataGameRepository repository;
    private final GamePersistenceConverter converter;

    @Override
    public Game save(Game game) {
        GameEntity entity = repository.findById(game.getId())
                .orElseGet(() -> {
                    GameEntity newEntity = new GameEntity();
                    newEntity.setId(game.getId());
                    return newEntity;
                });

        updateEntityFromDomain(game, entity);
        GameEntity savedEntity = repository.save(entity);
        return converter.toDomain(savedEntity);
    }

    @Override
    public Optional<Game> findById(String id) {
        return repository.findById(id).map(converter::toDomain);
    }

    @Override
    public Optional<Game> findByIdForUpdate(String id) {
        return repository.findWithLockById(id).map(converter::toDomain);
    }

    private void updateEntityFromDomain(Game game, GameEntity entity) {
        entity.setBoardSize(game.getBoardSize());
        entity.setStatus(game.getStatus());
        entity.setMoveCount(game.getMoveCount());

        syncMoves(game.getMoveHistory(), entity);
    }

    private void syncMoves(List<GameMove> moveHistory, GameEntity entity) {
        if (entity.getMoves() == null) {
            entity.setMoves(new ArrayList<>());
        }

        List<MoveEmbeddable> persistedMoves = entity.getMoves();
        if (persistedMoves.size() > moveHistory.size() || !matchesPersistedPrefix(persistedMoves, moveHistory)) {
            persistedMoves.clear();
        }

        for (int i = persistedMoves.size(); i < moveHistory.size(); i++) {
            persistedMoves.add(toEmbeddable(moveHistory.get(i)));
        }
    }

    private boolean matchesPersistedPrefix(List<MoveEmbeddable> persistedMoves, List<GameMove> moveHistory) {
        for (int i = 0; i < persistedMoves.size(); i++) {
            MoveEmbeddable persistedMove = persistedMoves.get(i);
            GameMove domainMove = moveHistory.get(i);

            if (persistedMove.getPlayer() != domainMove.player()
                    || persistedMove.getMoveRow() != domainMove.row()
                    || persistedMove.getMoveCol() != domainMove.col()) {
                return false;
            }
        }
        return true;
    }

    private MoveEmbeddable toEmbeddable(GameMove move) {
        return new MoveEmbeddable(move.player(), move.row(), move.col());
    }
}
