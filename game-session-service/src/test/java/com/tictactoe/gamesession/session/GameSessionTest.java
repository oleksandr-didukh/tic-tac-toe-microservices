package com.tictactoe.gamesession.session;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GameSessionTest {

    @Test
    void testConstructorsAndGettersSetters() {
        GameSession session = new GameSession("id-1", 3);
        assertEquals("id-1", session.getId());
        assertEquals(3, session.getBoardSize());
        assertEquals(SessionStatus.CREATED, session.getStatus());
        assertEquals(Player.X, session.getCurrentPlayer());
        assertTrue(session.getMoves().isEmpty());
        assertNull(session.getVersion());

        GameState state = new GameState();
        session.setCurrentGameState(state);
        assertEquals(state, session.getCurrentGameState());

        session.setId("id-2");
        assertEquals("id-2", session.getId());
        session.setBoardSize(4);
        assertEquals(4, session.getBoardSize());
        session.setStatus(SessionStatus.FINISHED);
        assertEquals(SessionStatus.FINISHED, session.getStatus());
        session.setCurrentPlayer(Player.O);
        assertEquals(Player.O, session.getCurrentPlayer());
        session.setMoves(List.of(new Move(Player.X, 0, 0)));
        assertEquals(1, session.getMoves().size());
        session.setVersion(1L);
        assertEquals(1L, session.getVersion());
        session.setFailureReason("boom");
        assertEquals("boom", session.getFailureReason());

        GameSession session2 = new GameSession("id-3", 5, SessionStatus.IN_PROGRESS, Player.X, List.of(), 2L, "failed");
        assertEquals("id-3", session2.getId());
        assertEquals(5, session2.getBoardSize());
        assertEquals(SessionStatus.IN_PROGRESS, session2.getStatus());
        assertEquals(Player.X, session2.getCurrentPlayer());
        assertEquals(2L, session2.getVersion());
        assertEquals("failed", session2.getFailureReason());
    }

    @Test
    void testStateTransitions() {
        GameSession session = new GameSession("id-1", 3);

        session.start();
        assertEquals(SessionStatus.IN_PROGRESS, session.getStatus());

        session.finish();
        assertEquals(SessionStatus.FINISHED, session.getStatus());

        assertThrows(IllegalStateException.class, session::start);
        assertThrows(IllegalStateException.class, session::cancel);
        assertThrows(IllegalStateException.class, session::finish);
    }

    @Test
    void testCancelFromCreated() {
        GameSession session = new GameSession("id-1", 3);
        session.cancel();
        assertEquals(SessionStatus.CANCELLED, session.getStatus());
    }

    @Test
    void testCancelFromInProgress() {
        GameSession session = new GameSession("id-1", 3);
        session.start();
        session.cancel();
        assertEquals(SessionStatus.CANCELLED, session.getStatus());
    }

    @Test
    void testFailFromCreatedAndInProgress() {
        GameSession created = new GameSession("id-1", 3);
        created.fail("Create failed");
        assertEquals(SessionStatus.FAILED, created.getStatus());
        assertEquals("Create failed", created.getFailureReason());

        GameSession inProgress = new GameSession("id-2", 3);
        inProgress.start();
        inProgress.fail("Runtime failed");
        assertEquals(SessionStatus.FAILED, inProgress.getStatus());
        assertEquals("Runtime failed", inProgress.getFailureReason());

        assertThrows(IllegalStateException.class, inProgress::finish);
        assertThrows(IllegalStateException.class, () -> inProgress.fail("Again"));
    }

    @Test
    void testSwitchPlayer() {
        GameSession session = new GameSession("id-1", 3);
        assertEquals(Player.X, session.getCurrentPlayer());
        session.switchPlayer();
        assertEquals(Player.O, session.getCurrentPlayer());
        session.switchPlayer();
        assertEquals(Player.X, session.getCurrentPlayer());
    }
}
