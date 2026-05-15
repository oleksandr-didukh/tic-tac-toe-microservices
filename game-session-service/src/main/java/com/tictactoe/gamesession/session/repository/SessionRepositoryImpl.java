package com.tictactoe.gamesession.session.repository;

import com.tictactoe.gamesession.session.GameSession;
import com.tictactoe.gamesession.session.Move;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class SessionRepositoryImpl implements SessionRepository {

    private final SpringDataSessionRepository repo;

    public SessionRepositoryImpl(SpringDataSessionRepository repo) {
        this.repo = repo;
    }

    @Override
    public GameSession save(GameSession session) {
        SessionEntity entity = repo.findById(session.getId()).orElseGet(SessionEntity::new);
        entity.setId(session.getId());
        entity.setBoardSize(session.getBoardSize());
        entity.setStatus(session.getStatus());
        entity.setCurrentPlayer(session.getCurrentPlayer());
        entity.setFailureReason(session.getFailureReason());
        entity.setVersion(session.getVersion());
        
        List<MoveEmbeddable> embeddableMoves = session.getMoves().stream()
                .map(m -> new MoveEmbeddable(m.getPlayer(), m.getRow(), m.getCol()))
                .toList();

        if (entity.getMoves() != null) {
            entity.getMoves().clear();
            entity.getMoves().addAll(embeddableMoves);
        } else {
            entity.setMoves(new ArrayList<>(embeddableMoves));
        }

        SessionEntity saved = repo.save(entity);
        session.setVersion(saved.getVersion());
        return session;
    }

    @Override
    public Optional<GameSession> findById(String id) {
        return repo.findById(id).map(this::toSession);
    }

    @Override
    public Optional<GameSession> findByIdForUpdate(String id) {
        return repo.findWithLockById(id).map(this::toSession);
    }

    private GameSession toSession(SessionEntity entity) {
        List<Move> moves = entity.getMoves() == null
                ? new ArrayList<>()
                : entity.getMoves().stream()
                        .map(m -> new Move(m.getPlayer(), m.getRow(), m.getCol()))
                        .toList();
        return new GameSession(
                entity.getId(),
                entity.getBoardSize(),
                entity.getStatus(),
                entity.getCurrentPlayer(),
                moves,
                entity.getVersion(),
                entity.getFailureReason()
        );
    }
}
