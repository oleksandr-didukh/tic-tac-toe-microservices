package com.tictactoe.gameengine.game.service;

import com.tictactoe.gameengine.exception.ConcurrentMoveException;
import com.tictactoe.gameengine.exception.GameNotFoundException;
import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.repository.GameRepository;
import jakarta.persistence.PessimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameServiceImpl implements GameService {

    private final GameRepository gameRepository;

    @Override
    @Transactional
    public Game createGame(String gameId, int boardSize) {
        log.info("Creating new game with id: {} and boardSize: {}", gameId, boardSize);
        if (gameRepository.findById(gameId).isPresent()) {
            log.warn("Attempt to create a game that already exists: {}", gameId);
            throw new IllegalArgumentException("Game with id " + gameId + " already exists");
        }
        Game game = new Game(gameId, boardSize);
        return gameRepository.save(game);
    }

    @Override
    @Transactional
    public Game makeMove(String gameId, Player player, int row, int col) {
        log.info("Processing move for gameId: {}, player: {}, row: {}, col: {}", gameId, player, row, col);
        try {
            Game game = gameRepository.findByIdForUpdate(gameId)
                    .orElseThrow(() -> {
                        log.warn("Move failed, game not found: {}", gameId);
                        return new GameNotFoundException(gameId);
                    });

            game.movePlayer(player, row, col);
            log.info("Move applied successfully. Game status: {}", game.getStatus());
            return gameRepository.save(game);
        } catch (PessimisticLockingFailureException | OptimisticLockingFailureException |
                 PessimisticLockException | jakarta.persistence.OptimisticLockException |
                 UnexpectedRollbackException ex) {
            log.warn("Concurrent move rejected for game {} because the game row is locked by another request.", gameId, ex);
            throw new ConcurrentMoveException(gameId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Game getGame(String gameId) {
        log.debug("Fetching game state for: {}", gameId);
        return gameRepository.findById(gameId)
                .orElseThrow(() -> {
                    log.warn("Game not found: {}", gameId);
                    return new GameNotFoundException(gameId);
                });
    }
}
