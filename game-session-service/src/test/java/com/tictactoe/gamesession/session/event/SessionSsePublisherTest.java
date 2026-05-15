package com.tictactoe.gamesession.session.event;

import com.tictactoe.gamesession.session.GameSession;
import com.tictactoe.gamesession.session.SessionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionSsePublisherTest {

    private SessionSsePublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new SessionSsePublisher();
    }

    @Test
    void testPublishAndStream() {
        GameSession session1 = new GameSession("sess-1", 3);
        List<SessionStreamEvent> received = new ArrayList<>();
        
        publisher.getStream("sess-1").subscribe(received::add);
        publisher.publishSessionUpdate(session1);
        
        assertEquals(1, received.size());
        assertEquals("session-update", received.get(0).name());
        assertEquals("sess-1", received.get(0).session().getId());
    }

    @Test
    void testPublishWithoutSubscribers() {
        GameSession session1 = new GameSession("sess-1", 3);
        // Should not throw any exception when there are no subscribers
        publisher.publishSessionUpdate(session1);
    }

    @Test
    void testCompleteStreamsOnShutdown() {
        AtomicBoolean completed = new AtomicBoolean(false);

        publisher.getStream("sess-1").subscribe(session -> { }, error -> { }, () -> completed.set(true));
        publisher.completeStreams();

        assertTrue(completed.get());
    }

    @Test
    void testTerminalUpdateCompletesStreamAfterFinalSession() {
        AtomicBoolean completed = new AtomicBoolean(false);
        List<SessionStreamEvent> received = new ArrayList<>();
        GameSession session = new GameSession("sess-1", 3);
        session.start();
        session.finish();

        publisher.getStream("sess-1").subscribe(received::add, error -> { }, () -> completed.set(true));
        publisher.publishSessionUpdate(session);

        assertEquals(1, received.size());
        assertEquals("session-update", received.get(0).name());
        assertEquals(SessionStatus.FINISHED, received.get(0).session().getStatus());
        assertTrue(completed.get());
    }

    @Test
    void testNewStreamAfterShutdownCompletesImmediately() {
        AtomicBoolean completed = new AtomicBoolean(false);
        List<SessionStreamEvent> received = new ArrayList<>();

        publisher.completeStreams();
        publisher.getStream("sess-1").subscribe(received::add, error -> { }, () -> completed.set(true));

        assertEquals("service-shutdown", received.get(0).name());
        assertTrue(completed.get());
    }
}
