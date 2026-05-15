package com.tictactoe.gamesession.session.service;

import com.tictactoe.gamesession.exception.GameEngineCommunicationException;
import com.tictactoe.gamesession.exception.GameEngineConcurrencyException;
import com.tictactoe.gamesession.exception.GameEngineInvalidRequestException;
import com.tictactoe.gamesession.exception.SessionNotFoundException;
import com.tictactoe.gamesession.session.*;
import com.tictactoe.gamesession.session.client.GameEngineClient;
import com.tictactoe.gamesession.session.delay.DelayService;
import com.tictactoe.gamesession.session.event.SessionEventPublisher;
import com.tictactoe.gamesession.session.repository.SessionRepository;
import com.tictactoe.gamesession.session.service.strategy.MoveStrategy;
import com.tictactoe.gamesession.session.service.strategy.MoveStrategyFactory;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {

    private static final String ENGINE_SESSION_IN_PROGRESS = "IN_PROGRESS";
    private static final long ENGINE_CONFLICT_BACKOFF_MS = 25;
    private static final int MAX_ENGINE_CONFLICT_RETRIES = 2;

    private final SessionRepository repositoryPort;
    private final GameEngineClient gameEngineClientPort;
    private final SessionEventPublisher eventPublisherPort;
    private final DelayService delayPort;
    private final MoveStrategyFactory moveStrategyFactory;
    private final SimulationExecutor simulationExecutor;

    @Override
    public GameSession createSession(int boardSize) {
        String sessionId = UUID.randomUUID().toString();
        log.info("Creating new game session with ID: {} and boardSize: {}", sessionId, boardSize);
        GameSession session = new GameSession(sessionId, boardSize);
        GameState gameState = gameEngineClientPort.createGame(sessionId, boardSize);
        session.setCurrentGameState(gameState);
        return persistAndEmit(session);
    }

    @Override
    @Transactional
    public void startSimulation(String sessionId, String strategyX, String strategyO, long delayMs) {
        log.info("Starting simulation for session: {}, strategyX: {}, strategyO: {}", sessionId, strategyX, strategyO);
        GameSession session = loadSessionForUpdateOrThrow(sessionId);

        MoveStrategy moveStrategyX = moveStrategyFactory.getStrategy(strategyX);
        MoveStrategy moveStrategyO = moveStrategyFactory.getStrategy(strategyO);

        session.start();
        persistAndEmit(session);

        try {
            simulationExecutor.execute(() -> runSimulation(sessionId, moveStrategyX, moveStrategyO, delayMs));
        } catch (RejectedExecutionException e) {
            log.warn("Cannot start simulation for session {}, service is shutting down", sessionId);
            failSimulation(sessionId, "Service is shutting down");
            throw new IllegalStateException("Service is shutting down; cannot start simulation", e);
        }
    }

    private void runSimulation(String sessionId, MoveStrategy moveStrategyX, MoveStrategy moveStrategyO, long delayMs) {
        int engineConflictRetries = 0;
        try {
            simulate(sessionId, moveStrategyX, moveStrategyO, delayMs, engineConflictRetries);
        } catch (RuntimeException e) {
            if (isConcurrencyFailure(e)) {
                log.warn("Simulation for session {} aborted due to concurrent state update", sessionId, e);
                return;
            }
            failSimulation(sessionId, failureMessage(e));
            log.error("Simulation failed for session: {}", sessionId, e);
        }
    }

    void simulate(String sessionId, MoveStrategy moveStrategyX, MoveStrategy moveStrategyO, long delayMs, int engineConflictRetries) {
        GameState currentState = gameEngineClientPort.getGame(sessionId);
        while (true) {
            GameSession session = loadSessionForUpdateOrThrow(sessionId);
            if (!isSessionActive(session)) {
                log.warn("Simulation stopped because session status is {}", session.getStatus());
                return;
            }

            if (!isEngineGameInProgress(currentState)) {
                log.info("Session {} is not in progress at engine level ({})", sessionId, currentState.getStatus());
                return;
            }

            // Give UI time to render previous move
            delayPort.delay(delayMs);

            session = loadSessionForUpdateOrThrow(sessionId);
            if (!isSessionActive(session)) {
                log.info("Simulation cancelled for session: {}", sessionId);
                return;
            }

            Player playerMakingMove = session.getCurrentPlayer();
            MoveStrategy currentStrategy = playerMakingMove == Player.X ? moveStrategyX : moveStrategyO;

            int[] nextMove = currentStrategy.determineNextMove(currentState);
            if (nextMove == null) {
                log.warn("No valid moves found for player {} in session {}", playerMakingMove, sessionId);
                return;
            }

            log.debug("Session {} - Player {} making move at [{}, {}]", sessionId, playerMakingMove, nextMove[0], nextMove[1]);
            GameState nextState;
            try {
                nextState = gameEngineClientPort.makeMove(
                        sessionId,
                        playerMakingMove,
                        nextMove[0],
                        nextMove[1]
                );
                engineConflictRetries = 0;
            } catch (GameEngineConcurrencyException ex) {
                engineConflictRetries++;
                if (engineConflictRetries > MAX_ENGINE_CONFLICT_RETRIES) {
                    throw ex;
                }

                log.warn("Session {} encountered engine concurrency conflict while applying move. Retry {} of {}.",
                        sessionId, engineConflictRetries, MAX_ENGINE_CONFLICT_RETRIES);
                delayPort.delay(Math.min(delayMs, ENGINE_CONFLICT_BACKOFF_MS));
                continue;
            }

            session = loadSessionForUpdateOrThrow(sessionId);
            if (!isSessionActive(session)) {
                return;
            }
            if (session.getCurrentPlayer() != playerMakingMove) {
                log.warn("Session {} current player changed before applying move. Restarting state check loop.", sessionId);
                continue;
            }

            session.getMoves().add(new Move(playerMakingMove, nextMove[0], nextMove[1]));
            session.setCurrentGameState(nextState);

            if (isEngineGameInProgress(nextState)) {
                session.switchPlayer();
            } else {
                log.info("Session {} finished with status: {}", sessionId, nextState.getStatus());
                session.finish();
            }

            GameSession persisted = persistAndEmit(session);
            if (!isSessionActive(persisted)) {
                return;
            }
            currentState = nextState;
        }
    }

    private void failSimulation(String sessionId, String reason) {
        repositoryPort.findByIdForUpdate(sessionId).ifPresentOrElse(session -> {
            if (canTransitionToFailed(session.getStatus())) {
                session.fail(reason);
                persistAndEmit(session);
            }
        }, () -> log.warn("Cannot mark missing session as failed: {}", sessionId));
    }

    private String failureMessage(Exception e) {
        if (e instanceof GameEngineCommunicationException) {
            return "Game engine is unavailable. The simulation was stopped.";
        }
        if (e instanceof GameEngineInvalidRequestException) {
            return "Invalid game move from simulation logic: " + e.getMessage();
        }
        if (e.getMessage() == null || e.getMessage().isBlank()) {
            return e.getClass().getSimpleName();
        }
        return e.getMessage();
    }

    @Override
    @Transactional
    public void cancelSession(String sessionId) {
        log.info("Cancelling session: {}", sessionId);
        GameSession session = loadSessionForUpdateOrThrow(sessionId);
        session.cancel();
        persistAndEmit(session);
    }

    @Override
    @Transactional(readOnly = true)
    public GameSession getSession(String sessionId) {
        log.debug("Fetching session: {}", sessionId);
        GameSession session = loadSessionOrThrow(sessionId);
        
        try {
            GameState currentState = gameEngineClientPort.getGame(sessionId);
            session.setCurrentGameState(currentState);
        } catch (RuntimeException ex) {
            log.warn("Could not fetch latest game state from engine for session: {}", sessionId, ex);
        }

        return session;
    }

    private GameSession loadSessionOrThrow(String sessionId) {
        return repositoryPort.findById(sessionId).orElseThrow(() -> sessionNotFound(sessionId));
    }

    private GameSession loadSessionForUpdateOrThrow(String sessionId) {
        return repositoryPort.findByIdForUpdate(sessionId).orElseThrow(() -> sessionNotFound(sessionId));
    }

    private SessionNotFoundException sessionNotFound(String sessionId) {
        log.warn("Session not found: {}", sessionId);
        return new SessionNotFoundException(sessionId);
    }

    private GameSession persistAndEmit(GameSession session) {
        GameSession saved = repositoryPort.save(session);
        eventPublisherPort.publishSessionUpdate(saved);
        return saved;
    }

    private boolean isSessionActive(GameSession session) {
        return session.getStatus() == SessionStatus.IN_PROGRESS;
    }

    private boolean isEngineGameInProgress(GameState currentState) {
        return ENGINE_SESSION_IN_PROGRESS.equals(currentState.getStatus());
    }

    private boolean canTransitionToFailed(SessionStatus status) {
        return status == SessionStatus.CREATED || status == SessionStatus.IN_PROGRESS;
    }

    private boolean isConcurrencyFailure(Exception e) {
        return e instanceof PessimisticLockingFailureException
                || e instanceof OptimisticLockingFailureException
                || e instanceof OptimisticLockException;
    }
}
