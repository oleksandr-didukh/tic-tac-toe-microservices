package com.tictactoe.gamesession.session.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VirtualThreadSimulationExecutorTest {

    @Test
    void testExecuteRunsTask() throws Exception {
        VirtualThreadSimulationExecutor executor = new VirtualThreadSimulationExecutor(
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(1)
        );
        CountDownLatch taskRan = new CountDownLatch(1);

        executor.execute(taskRan::countDown);

        assertTrue(taskRan.await(1, TimeUnit.SECONDS));
        executor.destroy();
    }

    @Test
    void testRejectsTasksAfterDestroy() {
        VirtualThreadSimulationExecutor executor = new VirtualThreadSimulationExecutor(
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(1)
        );

        executor.destroy();

        assertThrows(RejectedExecutionException.class, () -> executor.execute(() -> { }));
    }
}
