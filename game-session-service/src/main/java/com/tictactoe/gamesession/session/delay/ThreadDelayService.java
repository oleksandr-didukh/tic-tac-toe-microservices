package com.tictactoe.gamesession.session.delay;

import org.springframework.stereotype.Component;

@Component
public class ThreadDelayService implements DelayService {

    @Override
    public void delay(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
