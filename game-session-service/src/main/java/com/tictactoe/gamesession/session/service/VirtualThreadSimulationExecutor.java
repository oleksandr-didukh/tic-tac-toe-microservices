package com.tictactoe.gamesession.session.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
public class VirtualThreadSimulationExecutor implements SimulationExecutor, DisposableBean {

    private final ExecutorService executorService;
    private final Duration shutdownTimeout;
    private final AtomicBoolean acceptingTasks = new AtomicBoolean(true);

    @Autowired
    public VirtualThreadSimulationExecutor(
            @Value("${game-session.simulation.shutdown-timeout:25s}") Duration shutdownTimeout) {
        this(Executors.newVirtualThreadPerTaskExecutor(), shutdownTimeout);
    }

    VirtualThreadSimulationExecutor(ExecutorService executorService, Duration shutdownTimeout) {
        this.executorService = executorService;
        this.shutdownTimeout = shutdownTimeout;
    }

    @Override
    public void execute(Runnable task) {
        if (!acceptingTasks.get()) {
            throw new RejectedExecutionException("Simulation executor is shutting down");
        }

        try {
            executorService.submit(task);
        } catch (RejectedExecutionException e) {
            throw new RejectedExecutionException("Simulation executor is shutting down", e);
        }
    }

    @Override
    public void destroy() {
        acceptingTasks.set(false);
        executorService.shutdown();

        try {
            if (!executorService.awaitTermination(shutdownTimeout.toMillis(), TimeUnit.MILLISECONDS)) {
                log.warn("Timed out waiting {} for simulations to finish; interrupting remaining tasks", shutdownTimeout);
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executorService.shutdownNow();
        }
    }
}
