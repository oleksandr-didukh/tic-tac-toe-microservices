package com.tictactoe.gamesession.session;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GameSessionStateMachineTest {

    @Test
    void testValidTransitions() {
        GameSession session = new GameSession("sess-1", 3);
        assertEquals(SessionStatus.CREATED, session.getStatus());

        session.start();
        assertEquals(SessionStatus.IN_PROGRESS, session.getStatus());

        session.finish();
        assertEquals(SessionStatus.FINISHED, session.getStatus());
    }

    @Test
    void testInvalidStartTransition() {
        GameSession session = new GameSession("sess-1", 3);
        session.start();

        assertThrows(IllegalStateException.class, session::start); // Cannot start again

        session.finish();
        assertThrows(IllegalStateException.class, session::start); // Cannot start after finish
    }

    @Test
    void testInvalidFinishTransition() {
        GameSession session = new GameSession("sess-1", 3);
        assertThrows(IllegalStateException.class, session::finish); // Cannot finish from CREATED

        session.start();
        session.finish();
        
        assertThrows(IllegalStateException.class, session::finish); // Cannot finish again
    }
}
