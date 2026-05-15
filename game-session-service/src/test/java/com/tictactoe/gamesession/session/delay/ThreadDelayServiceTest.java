package com.tictactoe.gamesession.session.delay;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ThreadDelayServiceTest {

    private final ThreadDelayService delayService = new ThreadDelayService();

    @Test
    void testDelay() {
        long start = System.currentTimeMillis();
        delayService.delay(100);
        long duration = System.currentTimeMillis() - start;
        
        // Ensure it actually delayed (allowing a tiny buffer for fast OS scheduling)
        assertTrue(duration >= 90, "Delay should be at least ~100ms");
    }
}
