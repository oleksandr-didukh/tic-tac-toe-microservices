package com.tictactoe.gamesession.session.service;

import com.tictactoe.gamesession.exception.GameEngineCommunicationException;
import com.tictactoe.gamesession.exception.GameEngineConcurrencyException;
import com.tictactoe.gamesession.exception.GameEngineInvalidRequestException;
import com.tictactoe.gamesession.session.GameSession;
import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;
import com.tictactoe.gamesession.session.SessionStatus;
import com.tictactoe.gamesession.session.client.GameEngineClient;
import com.tictactoe.gamesession.session.delay.DelayService;
import com.tictactoe.gamesession.session.event.SessionEventPublisher;
import com.tictactoe.gamesession.session.repository.SessionRepository;
import com.tictactoe.gamesession.session.service.strategy.MoveStrategy;
import com.tictactoe.gamesession.session.service.strategy.MoveStrategyFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SessionServiceImplTest {

    private SessionRepository repositoryPort;
    private GameEngineClient gameEngineClientPort;
    private SessionEventPublisher eventPublisherPort;
    private DelayService delayPort;
    private MoveStrategy moveStrategyX;
    private MoveStrategy moveStrategyO;
    private MoveStrategyFactory moveStrategyFactory;
    private SimulationExecutor simulationExecutor;
    private SessionServiceImpl service;

    @BeforeEach
    void setUp() {
        repositoryPort = mock(SessionRepository.class);
        gameEngineClientPort = mock(GameEngineClient.class);
        eventPublisherPort = mock(SessionEventPublisher.class);
        delayPort = mock(DelayService.class);
        moveStrategyX = mock(MoveStrategy.class);
        moveStrategyO = mock(MoveStrategy.class);
        moveStrategyFactory = mock(MoveStrategyFactory.class);
        simulationExecutor = Runnable::run;
        
        when(moveStrategyFactory.getStrategy("RANDOM")).thenReturn(moveStrategyX);
        when(moveStrategyFactory.getStrategy("HEURISTIC")).thenReturn(moveStrategyO);
        when(repositoryPort.save(any(GameSession.class))).thenAnswer(i -> i.getArgument(0));
        when(repositoryPort.findByIdForUpdate(anyString())).thenAnswer(invocation ->
                repositoryPort.findById(invocation.getArgument(0)));
        
        service = new SessionServiceImpl(repositoryPort, gameEngineClientPort, eventPublisherPort, delayPort, moveStrategyFactory, simulationExecutor);
    }

    @Test
    void testCreateSession() {
        GameState mockState = new GameState();
        mockState.setId("test-1");
        mockState.setBoardSize(3);
        mockState.setStatus("IN_PROGRESS");
        
        when(gameEngineClientPort.createGame(anyString(), eq(3))).thenReturn(mockState);
        when(repositoryPort.save(any(GameSession.class))).thenAnswer(i -> i.getArgument(0));

        GameSession session = service.createSession(3);

        assertNotNull(session.getId());
        assertEquals(3, session.getBoardSize());
        assertEquals(SessionStatus.CREATED, session.getStatus());
        assertEquals(Player.X, session.getCurrentPlayer());
        
        verify(eventPublisherPort).publishSessionUpdate(session);
        verify(repositoryPort).save(session);
    }

    @Test
    void testSimulateSingleMoveAndEnd() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        
        GameState initialState = new GameState();
        initialState.setBoardSize(3);
        initialState.setBoard(new Player[3][3]);
        initialState.setStatus("IN_PROGRESS");
        
        GameState finalState = new GameState();
        finalState.setBoardSize(3);
        finalState.setBoard(new Player[3][3]);
        finalState.setStatus("WIN_X");
        
        when(gameEngineClientPort.getGame("sess-1")).thenReturn(initialState);
        when(moveStrategyX.determineNextMove(any(GameState.class))).thenReturn(new int[]{0, 0});
        when(gameEngineClientPort.makeMove(eq("sess-1"), any(Player.class), anyInt(), anyInt()))
                .thenReturn(finalState);

        service.simulate("sess-1", moveStrategyX, moveStrategyO, 500, 0);

        assertEquals(SessionStatus.FINISHED, session.getStatus());
        assertEquals(1, session.getMoves().size());
        assertEquals(Player.X, session.getMoves().get(0).getPlayer());
        
        verify(delayPort).delay(500);
        verify(eventPublisherPort, atLeastOnce()).publishSessionUpdate(session);
    }

    @Test
    void testSimulateMultipleMovesWithDifferentStrategies() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));

        GameState s1 = new GameState(); s1.setStatus("IN_PROGRESS");
        GameState s2 = new GameState(); s2.setStatus("IN_PROGRESS");
        GameState s3 = new GameState(); s3.setStatus("WIN_X");

        when(gameEngineClientPort.getGame("sess-1")).thenReturn(s1);
        
        // Strategy X move
        when(moveStrategyX.determineNextMove(s1)).thenReturn(new int[]{0, 0});
        when(gameEngineClientPort.makeMove("sess-1", Player.X, 0, 0)).thenReturn(s2);
        
        // Strategy O move
        when(moveStrategyO.determineNextMove(s2)).thenReturn(new int[]{1, 1});
        when(gameEngineClientPort.makeMove("sess-1", Player.O, 1, 1)).thenReturn(s3);

        service.simulate("sess-1", moveStrategyX, moveStrategyO, 100, 0);

        assertEquals(SessionStatus.FINISHED, session.getStatus());
        assertEquals(2, session.getMoves().size());
        assertEquals(Player.X, session.getMoves().get(0).getPlayer());
        assertEquals(Player.O, session.getMoves().get(1).getPlayer());
        
        verify(moveStrategyX).determineNextMove(s1);
        verify(moveStrategyO).determineNextMove(s2);
    }

    @Test
    void testCancelSession() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));

        service.cancelSession("sess-1");

        assertEquals(SessionStatus.CANCELLED, session.getStatus());
        verify(repositoryPort).save(session);
        verify(eventPublisherPort).publishSessionUpdate(session);
    }

    @Test
    void testGetSession_Success() {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        GameState mockState = new GameState();
        mockState.setId("sess-1");
        when(gameEngineClientPort.getGame("sess-1")).thenReturn(mockState);

        GameSession result = service.getSession("sess-1");

        assertEquals(mockState, result.getCurrentGameState());
    }

    @Test
    void testGetSession_EngineClientFails() {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        when(gameEngineClientPort.getGame("sess-1")).thenThrow(new RuntimeException("Engine down"));

        GameSession result = service.getSession("sess-1");

        assertNotNull(result);
        assertEquals("sess-1", result.getId());
    }

    @Test
    void testSimulate_NoMovesLeft() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        
        GameState s1 = new GameState(); s1.setStatus("IN_PROGRESS");
        when(gameEngineClientPort.getGame("sess-1")).thenReturn(s1);
        
        // Return null to simulate no moves left
        when(moveStrategyX.determineNextMove(s1)).thenReturn(null);

        service.simulate("sess-1", moveStrategyX, moveStrategyO, 100, 0);

        assertEquals(SessionStatus.IN_PROGRESS, session.getStatus());
        assertEquals(0, session.getMoves().size());
    }

    @Test
    void testSimulate_RetriesOnEngineConcurrencyConflict() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));

        GameState inProgress = new GameState();
        inProgress.setStatus("IN_PROGRESS");
        GameState finished = new GameState();
        finished.setStatus("WIN_X");

        when(gameEngineClientPort.getGame("sess-1")).thenReturn(inProgress);
        when(moveStrategyX.determineNextMove(inProgress)).thenReturn(new int[]{0, 0});

        when(gameEngineClientPort.makeMove(eq("sess-1"), eq(Player.X), eq(0), eq(0)))
                .thenThrow(new GameEngineConcurrencyException("Concurrent move conflict"))
                .thenReturn(finished);

        service.simulate("sess-1", moveStrategyX, moveStrategyO, 0, 0);

        assertEquals(SessionStatus.FINISHED, session.getStatus());
        assertEquals(1, session.getMoves().size());
        assertEquals(Player.X, session.getMoves().get(0).getPlayer());

        verify(gameEngineClientPort, times(2)).makeMove(eq("sess-1"), eq(Player.X), eq(0), eq(0));
    }

    @Test
    void testSimulate_CancelledMidway() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        
        GameSession cancelledSession = new GameSession("sess-1", 3);
        cancelledSession.cancel();

        when(repositoryPort.findById("sess-1"))
                .thenReturn(Optional.of(session)) // First check
                .thenReturn(Optional.of(cancelledSession)); // Check inside loop
        
        GameState s1 = new GameState(); s1.setStatus("IN_PROGRESS");
        when(gameEngineClientPort.getGame("sess-1")).thenReturn(s1);

        service.simulate("sess-1", moveStrategyX, moveStrategyO, 100, 0);

        verify(gameEngineClientPort, never()).makeMove(any(), any(), anyInt(), anyInt());
    }

    @Test
    void testStartSimulation_InvalidStrategyFailsBeforeStart() {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        when(moveStrategyFactory.getStrategy("UNKNOWN")).thenThrow(new IllegalArgumentException("Unknown move strategy: UNKNOWN"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.startSimulation("sess-1", "UNKNOWN", "RANDOM", 100));

        assertEquals("Unknown move strategy: UNKNOWN", ex.getMessage());
        assertEquals(SessionStatus.CREATED, session.getStatus());
        verify(repositoryPort, never()).save(session);
    }

    @Test
    void testStartSimulation_ConcurrentCallCannotStartSecondSimulation() throws InterruptedException {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));

        CountDownLatch waitForGetState = new CountDownLatch(1);
        CountDownLatch continueSimulation = new CountDownLatch(1);

        when(gameEngineClientPort.getGame("sess-1")).thenAnswer(invocation -> {
            waitForGetState.countDown();
            if (!continueSimulation.await(2, TimeUnit.SECONDS)) {
                throw new RuntimeException("Timed out");
            }
            return buildInProgressState();
        });
        when(moveStrategyX.determineNextMove(any(GameState.class))).thenReturn(null);

        service = new SessionServiceImpl(
                repositoryPort,
                gameEngineClientPort,
                eventPublisherPort,
                delayPort,
                moveStrategyFactory,
                task -> new Thread(task).start()
        );

        service.startSimulation("sess-1", "RANDOM", "RANDOM", 25);
        assertTrue(waitForGetState.await(1, TimeUnit.SECONDS));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.startSimulation("sess-1", "RANDOM", "RANDOM", 25));
        assertTrue(ex.getMessage().contains("Cannot start session from state"));

        continueSimulation.countDown();
    }

    @Test
    void testStartSimulation_BackgroundFailureMarksSessionFailed() throws InterruptedException {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        when(gameEngineClientPort.getGame("sess-1")).thenThrow(new RuntimeException("Engine down"));

        service.startSimulation("sess-1", "RANDOM", "RANDOM", 100);

        assertEquals(SessionStatus.FAILED, session.getStatus());
        assertEquals("Engine down", session.getFailureReason());
        verify(eventPublisherPort, atLeastOnce()).publishSessionUpdate(session);
    }

    @Test
    void testStartSimulation_EngineConnectionFailureUsesFriendlyMessage() {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        when(gameEngineClientPort.getGame("sess-1")).thenThrow(new GameEngineCommunicationException("Connection refused"));

        service.startSimulation("sess-1", "RANDOM", "RANDOM", 100);

        assertEquals(SessionStatus.FAILED, session.getStatus());
        assertEquals("Game engine is unavailable. The simulation was stopped.", session.getFailureReason());
        verify(eventPublisherPort, atLeastOnce()).publishSessionUpdate(session);
    }

    @Test
    void testStartSimulation_InvalidMoveFromEngineMarksSessionFailed() {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        when(gameEngineClientPort.getGame("sess-1"))
                .thenReturn(buildInProgressState())
                .thenReturn(buildInProgressState());
        when(moveStrategyX.determineNextMove(any(GameState.class))).thenReturn(new int[]{0, 0});
        when(gameEngineClientPort.makeMove(eq("sess-1"), any(Player.class), anyInt(), anyInt()))
                .thenThrow(new GameEngineInvalidRequestException("Cell is already occupied"));

        service.startSimulation("sess-1", "RANDOM", "RANDOM", 100);

        assertEquals(SessionStatus.FAILED, session.getStatus());
        assertEquals("Invalid game move from simulation logic: Cell is already occupied", session.getFailureReason());
        verify(eventPublisherPort, atLeastOnce()).publishSessionUpdate(session);
    }

    private GameState buildInProgressState() {
        GameState state = new GameState();
        state.setBoardSize(3);
        state.setStatus("IN_PROGRESS");
        state.setBoard(new Player[3][3]);
        return state;
    }

    @Test
    void testStartSimulation_WhenExecutorRejectsMarksSessionFailed() {
        GameSession session = new GameSession("sess-1", 3);
        when(repositoryPort.findById("sess-1")).thenReturn(Optional.of(session));
        service = new SessionServiceImpl(
                repositoryPort,
                gameEngineClientPort,
                eventPublisherPort,
                delayPort,
                moveStrategyFactory,
                task -> {
                    throw new RejectedExecutionException("shutting down");
                }
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.startSimulation("sess-1", "RANDOM", "RANDOM", 100));

        assertEquals("Service is shutting down; cannot start simulation", ex.getMessage());
        assertEquals(SessionStatus.FAILED, session.getStatus());
        assertEquals("Service is shutting down", session.getFailureReason());
        verify(eventPublisherPort, atLeastOnce()).publishSessionUpdate(session);
    }
}
