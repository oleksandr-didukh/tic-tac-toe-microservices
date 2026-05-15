package com.tictactoe.gamesession.session.event;

import com.tictactoe.gamesession.session.GameSession;
import com.tictactoe.gamesession.session.SessionStatus;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class SessionSsePublisher implements SessionEventPublisher {

    private final ConcurrentHashMap<String, Sinks.Many<SessionStreamEvent>> sinks = new ConcurrentHashMap<>();
    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);

    @Override
    public void publishSessionUpdate(GameSession session) {
        if (shuttingDown.get()) {
            return;
        }

        Sinks.Many<SessionStreamEvent> sink = sinks.get(session.getId());
        if (sink != null) {
            sink.tryEmitNext(SessionStreamEvent.update(session));
            if (isTerminal(session)) {
                sink.tryEmitComplete();
                sinks.remove(session.getId(), sink);
            }
        }
    }

    public Flux<SessionStreamEvent> getStream(String sessionId) {
        if (shuttingDown.get()) {
            return Flux.just(SessionStreamEvent.serviceShutdown());
        }

        Sinks.Many<SessionStreamEvent> sink = sinks.computeIfAbsent(sessionId, id -> Sinks.many().multicast().onBackpressureBuffer());
        return sink.asFlux()
                .doFinally(signal -> {
                    if (sink.currentSubscriberCount() == 0) {
                        sinks.remove(sessionId, sink);
                    }
                });
    }

    @PreDestroy
    void completeStreams() {
        if (!shuttingDown.compareAndSet(false, true)) {
            return;
        }

        sinks.values().forEach(sink -> {
            sink.tryEmitNext(SessionStreamEvent.serviceShutdown());
            sink.tryEmitComplete();
        });
        sinks.clear();
    }

    private boolean isTerminal(GameSession session) {
        return session.getStatus() == SessionStatus.FINISHED
                || session.getStatus() == SessionStatus.CANCELLED
                || session.getStatus() == SessionStatus.FAILED;
    }
}
